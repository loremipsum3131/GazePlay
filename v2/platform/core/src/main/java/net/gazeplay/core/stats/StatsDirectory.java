package net.gazeplay.core.stats;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Writer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The statistics directory of one profile (v1 {@code <profile>/statistics}, ADR-0011):
 * {@code <directory>/<legacyName or id>/<yyyy-MM-dd>/<yyyy-MM-dd-HH-mm-ss>-session.json}, next to the v1
 * {@code -replayData.json} files, which are only ever read.
 * <p>
 * Every method does blocking I/O: call them from a background thread ({@link StatsService}). Every path read,
 * written or deleted is confined to the directory: symbolic links are never followed, and files larger than
 * {@link #MAX_FILE_BYTES} are not read.
 */
public final class StatsDirectory {

    private static final Logger log = LoggerFactory.getLogger(StatsDirectory.class);

    /** Largest statistics file read (a v1 file of a long game with every sample is a few megabytes). */
    public static final long MAX_FILE_BYTES = 64L * 1024 * 1024;
    /** Most sessions listed: older ones are not read. */
    public static final int MAX_SESSIONS = 5_000;

    static final String SESSION_SUFFIX = "-session.json";
    static final String V1_SUFFIX = "-replayData.json";

    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern DATE_FOLDER = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern FILE_NAME =
        Pattern.compile("\\d{4}-\\d{2}-\\d{2}-\\d{2}-\\d{2}-\\d{2}(-\\d{1,3})?(-session|-replayData)\\.json");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss");

    private final Path directory;

    /** Statistics in {@code directory}, the profile's statistics directory (it may not exist yet). */
    public StatsDirectory(Path directory) {
        this.directory = directory.toAbsolutePath().normalize();
    }

    /** Statistics directory of the default profile, as in v1: {@code ~/GazePlay/statistics}. */
    public static Path defaultDirectory(Path userHome) {
        return userHome.resolve("GazePlay").resolve("statistics");
    }

    public Path path() {
        return directory;
    }

    /** One file found by {@link #list()} and its summary (no positions). */
    public record StoredSession(Path file, SessionRecord summary) {
        public StoredSession {
            Objects.requireNonNull(file, "file");
            Objects.requireNonNull(summary, "summary");
        }
    }

    /**
     * Writes {@code record} atomically (a temporary file in the same folder, then a move): a game interrupted
     * by a crash leaves no half-written file.
     *
     * @return the file written
     */
    public Path save(SessionRecord record) throws IOException {
        Path folder = directory.resolve(folderName(record)).resolve(DAY.format(record.start()));
        checkConfined(folder);
        Files.createDirectories(folder);
        Path temporary = Files.createTempFile(folder, ".session-", ".tmp");
        try {
            try (Writer out = new BufferedWriter(new java.io.OutputStreamWriter(
                Files.newOutputStream(temporary), StandardCharsets.UTF_8))) {
                SessionFormat.write(record, out);
            }
            String timestamp = TIMESTAMP.format(record.start());
            for (int attempt = 0; attempt < 100; attempt++) {
                Path target = folder.resolve(timestamp + (attempt == 0 ? "" : "-" + attempt) + SESSION_SUFFIX);
                if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                    move(temporary, target);
                    log.info("Statistics saved to {}", target);
                    return target;
                }
            }
            throw new IOException("Too many sessions at " + timestamp);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void move(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to);
        }
    }

    /** The v1 name of the game when it is a plain name, else its v2 identifier (always a plain name). */
    static String folderName(SessionRecord record) {
        if (SAFE_NAME.matcher(record.legacyName()).matches()) {
            return record.legacyName();
        }
        if (SAFE_NAME.matcher(record.gameId()).matches()) {
            return record.gameId();
        }
        throw new IllegalArgumentException("No usable folder name for " + record.gameId());
    }

    /**
     * Summaries of every v2 and v1 game of the profile, most recent first. Unreadable, corrupt or too large
     * files are skipped (and logged).
     */
    public List<StoredSession> list() {
        List<Path> files = new ArrayList<>();
        try {
            for (Path game : children(directory)) {
                if (!Files.isDirectory(game, LinkOption.NOFOLLOW_LINKS)) {
                    continue;
                }
                for (Path day : children(game)) {
                    if (!Files.isDirectory(day, LinkOption.NOFOLLOW_LINKS)
                        || !DATE_FOLDER.matcher(day.getFileName().toString()).matches()) {
                        continue;
                    }
                    for (Path file : children(day)) {
                        if (FILE_NAME.matcher(file.getFileName().toString()).matches()
                            && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                            files.add(file);
                        }
                    }
                }
            }
        } catch (IOException e) {
            log.warn("Cannot list the statistics in {}", directory, e);
        }
        // File names start with the date and time: the most recent first, before reading anything.
        files.sort(Comparator.comparing((Path file) -> file.getFileName().toString()).reversed());
        List<StoredSession> sessions = new ArrayList<>();
        for (Path file : files.subList(0, Math.min(files.size(), MAX_SESSIONS))) {
            try {
                sessions.add(new StoredSession(file, read(file, false)));
            } catch (IOException | RuntimeException e) {
                log.warn("Ignored statistics file {}: {}", file, e.getMessage());
            }
        }
        sessions.sort(Comparator.comparing((StoredSession s) -> s.summary().start().toInstant()).reversed());
        return sessions;
    }

    private static List<Path> children(Path folder) throws IOException {
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) {
            return List.of();
        }
        List<Path> children = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
            for (Path child : stream) {
                children.add(child);
            }
        }
        return children;
    }

    /**
     * Reads one game with its positions.
     *
     * @param file a file of this directory, as returned by {@link #list()}
     * @throws IOException if it is outside the directory, too large, unreadable or not a statistics file
     */
    public SessionRecord load(Path file) throws IOException {
        return read(file, true);
    }

    private SessionRecord read(Path file, boolean withPoints) throws IOException {
        Path checked = checkConfined(file);
        if (!Files.isRegularFile(checked, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Not a regular file: " + checked);
        }
        long size = Files.size(checked);
        if (size > MAX_FILE_BYTES) {
            throw new IOException("File too large (" + size + " bytes): " + checked);
        }
        // Malformed UTF-8 is an error, not silently replaced: the file is corrupt.
        var decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT);
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
            Files.newInputStream(checked, LinkOption.NOFOLLOW_LINKS), decoder))) {
            return SessionFormat.read(in, MAX_FILE_BYTES, withPoints);
        }
    }

    /**
     * Writes every file of the directory (v1 images and files included) into the zip {@code target}, chosen
     * by the user, outside the directory (the user already agreed to replace an existing file). Written to a
     * temporary file next to {@code target}, then moved.
     *
     * @return the number of files exported
     */
    public int exportZip(Path target) throws IOException {
        Path zip = target.toAbsolutePath().normalize();
        if (zip.startsWith(directory)) {
            throw new IOException("The export cannot be written inside the statistics directory");
        }
        Path parent = Objects.requireNonNull(zip.getParent(), "parent");
        Path temporary = Files.createTempFile(parent, ".gazeplay-export-", ".tmp");
        int[] count = {0};
        try {
            try (OutputStream file = Files.newOutputStream(temporary);
                 ZipOutputStream out = new ZipOutputStream(file, StandardCharsets.UTF_8)) {
                if (Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
                    Files.walkFileTree(directory, new SimpleFileVisitor<>() {
                        @Override
                        public FileVisitResult visitFile(Path path, BasicFileAttributes attributes) throws IOException {
                            if (attributes.isRegularFile()) {
                                String name = directory.relativize(path).toString().replace('\\', '/');
                                out.putNextEntry(new ZipEntry("statistics/" + name));
                                Files.copy(path, out);
                                out.closeEntry();
                                count[0]++;
                            }
                            return FileVisitResult.CONTINUE;
                        }
                    });
                }
            }
            try {
                Files.move(temporary, zip, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, zip, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        log.info("{} statistics files exported to {}", count[0], zip);
        return count[0];
    }

    /**
     * Deletes every file and folder of the directory (v1 and v2 statistics of the profile); the directory
     * itself stays. Symbolic links are deleted, never followed.
     *
     * @return the number of files deleted
     */
    public int deleteAll() throws IOException {
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            return 0;
        }
        int[] count = {0};
        Files.walkFileTree(directory, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path path, BasicFileAttributes attributes) throws IOException {
                Files.delete(path);
                count[0]++;
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path folder, IOException failure) throws IOException {
                if (failure != null) {
                    throw failure;
                }
                if (!folder.equals(directory)) {
                    Files.delete(folder);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        log.info("{} statistics files deleted from {}", count[0], directory);
        return count[0];
    }

    /** Fails unless {@code path} lies in the directory once normalized, and no part of it is a symbolic link. */
    private Path checkConfined(Path path) throws IOException {
        Path normalized = path.toAbsolutePath().normalize();
        if (!normalized.startsWith(directory) || normalized.equals(directory)) {
            throw new IOException("Outside the statistics directory: " + path);
        }
        for (Path part = normalized; !part.equals(directory); part = part.getParent()) {
            if (Files.isSymbolicLink(part)) {
                throw new IOException("Symbolic link in a statistics path: " + part);
            }
        }
        return normalized;
    }
}
