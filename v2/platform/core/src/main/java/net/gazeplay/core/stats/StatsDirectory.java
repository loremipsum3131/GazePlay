package net.gazeplay.core.stats;

import net.gazeplay.core.files.ConfinedPaths;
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
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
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
    /** Reports of results written by games ({@link net.gazeplay.sdk.Report}, ADR-0015). */
    static final String REPORT_SUFFIX = "-report.csv";
    private static final String EXPORT_PREFIX = ".gazeplay-export-";

    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern DATE_FOLDER = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern FILE_NAME =
        Pattern.compile("\\d{4}-\\d{2}-\\d{2}-\\d{2}-\\d{2}-\\d{2}(-\\d{1,3})?(-session|-replayData)\\.json");
    private static final Pattern REPORT_NAME =
        Pattern.compile("\\d{4}-\\d{2}-\\d{2}-\\d{2}-\\d{2}-\\d{2}(-\\d{1,3})?-report\\.csv");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss");
    private static final int TIMESTAMP_LENGTH = "yyyy-MM-dd-HH-mm-ss".length();

    private final Path directory;
    /** Folder {@link #directory} must lie in, links resolved (the profile folder). */
    private final Path root;

    /**
     * Statistics in {@code directory}, the profile's statistics directory (it may not exist yet), which must not
     * be a link.
     */
    public StatsDirectory(Path directory) {
        this(directory, directory.toAbsolutePath().normalize().getParent());
    }

    /**
     * Statistics in {@code directory} (it may not exist yet), inside {@code root}: nothing between them may be a
     * link. {@code root} is the folder of the profile ({@code ~/GazePlay} for the default profile): a profile
     * folder that is itself a link (to another disk, as v1 allows) is followed, and the statistics are confined
     * to its real folder; {@code statistics} and everything below it are never followed.
     */
    public StatsDirectory(Path directory, Path root) {
        this.directory = directory.toAbsolutePath().normalize();
        this.root = Objects.requireNonNull(root, "root").toAbsolutePath().normalize();
        if (!this.directory.startsWith(this.root) || this.directory.equals(this.root)) {
            throw new IllegalArgumentException(directory + " is not inside " + root);
        }
    }

    /**
     * Fails when the directory, or a folder between it and the GazePlay folder, is a link or leads elsewhere
     * once links are resolved: checked before anything is read, created, written or deleted.
     */
    private void checkDirectory() throws IOException {
        ConfinedPaths.requireNoLinkBelow(root, directory);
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
        checkDirectory();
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

    /**
     * Writes the report {@code csv} of a game ({@link net.gazeplay.sdk.Report}, ADR-0015) as
     * {@code <game>/<yyyy-MM-dd>/<yyyy-MM-dd-HH-mm-ss>[-n]-report.csv}, UTF-8, atomically, next to the sessions: the
     * export and the deletion of the statistics include it, and so does the purge of old statistics.
     *
     * @param legacyName v1 name of the game (folder name), or empty
     * @param gameId     v2 identifier, the folder name when {@code legacyName} is not a plain name
     * @param time       when the report was made (local time of the name)
     * @return the file written
     */
    public Path saveReport(String legacyName, String gameId, java.time.OffsetDateTime time, String csv)
        throws IOException {
        Objects.requireNonNull(csv, "csv");
        Path folder = directory.resolve(folderName(legacyName, gameId)).resolve(DAY.format(time));
        checkDirectory();
        checkConfined(folder);
        Files.createDirectories(folder);
        Path temporary = Files.createTempFile(folder, ".report-", ".tmp");
        try {
            Files.writeString(temporary, csv, StandardCharsets.UTF_8);
            String timestamp = TIMESTAMP.format(time);
            for (int attempt = 0; attempt < 100; attempt++) {
                Path target = folder.resolve(timestamp + (attempt == 0 ? "" : "-" + attempt) + REPORT_SUFFIX);
                if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                    move(temporary, target);
                    log.info("Report saved to {}", target);
                    return target;
                }
            }
            throw new IOException("Too many reports at " + timestamp);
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
        return folderName(record.legacyName(), record.gameId());
    }

    /** The v1 name of the game when it is a plain name, else its v2 identifier (always a plain name). */
    static String folderName(String legacyName, String gameId) {
        if (legacyName != null && SAFE_NAME.matcher(legacyName).matches()) {
            return legacyName;
        }
        if (gameId != null && SAFE_NAME.matcher(gameId).matches()) {
            return gameId;
        }
        throw new IllegalArgumentException("No usable folder name for " + gameId);
    }

    /**
     * Summaries of every v2 and v1 game of the profile, most recent first. Unreadable, corrupt, hostile or too
     * large files and folders are skipped (and logged): one of them never hides the others. Stops early, with
     * what was read, when the thread is interrupted (screen closed).
     */
    public List<StoredSession> list() {
        try {
            checkDirectory();
        } catch (IOException e) {
            log.warn("Statistics not read: {}", e.getMessage());
            return List.of();
        }
        List<Path> files = new ArrayList<>();
        for (Path game : childrenOrNone(directory)) {
            if (!Files.isDirectory(game, LinkOption.NOFOLLOW_LINKS)) {
                continue;
            }
            for (Path day : childrenOrNone(game)) {
                if (!Files.isDirectory(day, LinkOption.NOFOLLOW_LINKS)
                    || !DATE_FOLDER.matcher(day.getFileName().toString()).matches()) {
                    continue;
                }
                for (Path file : childrenOrNone(day)) {
                    if (FILE_NAME.matcher(file.getFileName().toString()).matches()
                        && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                        files.add(file);
                    }
                }
            }
        }
        // File names start with the date and time: the most recent first, before reading anything.
        files.sort(Comparator.comparing((Path file) -> file.getFileName().toString()).reversed());
        List<StoredSession> sessions = new ArrayList<>();
        for (Path file : files.subList(0, Math.min(files.size(), MAX_SESSIONS))) {
            if (Thread.currentThread().isInterrupted()) {
                break;
            }
            try {
                sessions.add(new StoredSession(file, read(file, false)));
            } catch (IOException | RuntimeException | StackOverflowError e) {
                log.warn("Ignored statistics file {}: {}", file, e.getMessage());
            }
        }
        sessions.sort(Comparator.comparing((StoredSession s) -> s.summary().start().toInstant()).reversed());
        return sessions;
    }

    /** The entries of {@code folder}, or none (logged) when it cannot be read. */
    private static List<Path> childrenOrNone(Path folder) {
        try {
            return children(folder);
        } catch (IOException | RuntimeException e) {
            log.warn("Cannot list the statistics in {}: {}", folder, e.getMessage());
            return List.of();
        }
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
        checkDirectory();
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
        checkDirectory();
        Path zip = target.toAbsolutePath().normalize();
        if (zip.startsWith(directory)) {
            throw new IOException("The export cannot be written inside the statistics directory");
        }
        Path parent = Objects.requireNonNull(zip.getParent(), "parent");
        // Also through a link: the zip would be walked while it is written.
        if (Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
            && parent.toRealPath().startsWith(directory.toRealPath())) {
            throw new IOException("The export cannot be written inside the statistics directory");
        }
        Path temporary = Files.createTempFile(parent, EXPORT_PREFIX, ".tmp");
        int[] count = {0};
        try {
            try (OutputStream file = Files.newOutputStream(temporary);
                 ZipOutputStream out = new ZipOutputStream(file, StandardCharsets.UTF_8)) {
                if (Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
                    Files.walkFileTree(directory, new SimpleFileVisitor<>() {
                        @Override
                        public FileVisitResult visitFile(Path path, BasicFileAttributes attributes) throws IOException {
                            String fileName = path.getFileName().toString();
                            // An export in progress (this one, or one left by a crash) is never exported.
                            boolean export = fileName.startsWith(EXPORT_PREFIX) && fileName.endsWith(".tmp");
                            if (attributes.isRegularFile() && !export) {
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
        checkDirectory();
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

    /**
     * Deletes the v2 sessions ({@code -session.json}) and reports ({@code -report.csv}) that started before
     * {@code cutoff} ({@code STATS_RETENTION_DAYS},
     * ADR-0012), then the day and game folders left empty. The start is that of the file name (local time), so
     * no file is read. Only regular files named as v2 sessions, in {@code <game>/<yyyy-MM-dd>/} folders, are
     * deleted: v1 files ({@code -replayData.json}, images, CSV), files of unknown name and links are never
     * touched, and links are never followed. A file that cannot be deleted is logged and skipped. Stops early,
     * with what was deleted, when the thread is interrupted.
     *
     * @return the number of files deleted
     * @throws IOException when the directory is a link, leads out of the GazePlay folder or cannot be listed
     */
    public int purgeSessionsBefore(Instant cutoff) throws IOException {
        Objects.requireNonNull(cutoff, "cutoff");
        checkDirectory();
        int count = 0;
        for (Path game : children(directory)) {
            if (!Files.isDirectory(game, LinkOption.NOFOLLOW_LINKS)) {
                continue;
            }
            boolean emptiedDay = false;
            for (Path day : childrenOrNone(game)) {
                if (Thread.currentThread().isInterrupted()) {
                    log.info("{} old statistics files deleted from {} (interrupted)", count, directory);
                    return count;
                }
                if (!Files.isDirectory(day, LinkOption.NOFOLLOW_LINKS)
                    || !DATE_FOLDER.matcher(day.getFileName().toString()).matches()) {
                    continue;
                }
                int deletedHere = 0;
                for (Path file : childrenOrNone(day)) {
                    Optional<Instant> start = sessionStart(file.getFileName().toString());
                    if (start.isPresent() && start.get().isBefore(cutoff)
                        && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                        try {
                            Files.delete(checkConfined(file));
                            deletedHere++;
                        } catch (IOException e) {
                            // One file that cannot be deleted never keeps the others.
                            log.warn("Old statistics file not deleted {}: {}", file, e.getMessage());
                        }
                    }
                }
                count += deletedHere;
                // Only folders this purge emptied: an empty folder left by someone else stays.
                emptiedDay |= deletedHere > 0 && deleteIfEmpty(day);
            }
            if (emptiedDay) {
                deleteIfEmpty(game);
            }
        }
        log.info("{} statistics files older than {} deleted from {}", count, cutoff, directory);
        return count;
    }

    /**
     * Start of a v2 session from its file name ({@code yyyy-MM-dd-HH-mm-ss[-n]-session.json}), or time of a report
     * ({@code ...-report.csv}, ADR-0015), local time.
     */
    static Optional<Instant> sessionStart(String fileName) {
        boolean session = fileName.endsWith(SESSION_SUFFIX) && FILE_NAME.matcher(fileName).matches();
        if (!session && !REPORT_NAME.matcher(fileName).matches()) {
            return Optional.empty();
        }
        try {
            LocalDateTime start = LocalDateTime.parse(fileName.substring(0, TIMESTAMP_LENGTH), TIMESTAMP);
            return Optional.of(start.atZone(ZoneId.systemDefault()).toInstant());
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    /** Deletes {@code folder} (never a link) when nothing is left in it; returns whether it was deleted. */
    private boolean deleteIfEmpty(Path folder) {
        try {
            if (Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS) && children(folder).isEmpty()) {
                Files.delete(checkConfined(folder));
                return true;
            }
        } catch (IOException e) {
            log.warn("Statistics folder not deleted {}: {}", folder, e.getMessage());
        }
        return false;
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
