package net.gazeplay.legacy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * SHA-256 manifest of the 1.x distribution shipped with the installer (ADR-0010, security audit): written at
 * packaging time next to the distribution ({@code legacy.sha256} beside {@code legacy/}, so that a writable
 * {@code legacy/} cannot rewrite it) and checked before every launch of a 1.x game.
 * <p>
 * Format: one line per regular file, {@code <64 lowercase hex digits><two spaces><relative path>}, paths with
 * {@code /} separators, sorted (the output of {@code sha256sum}, so it can also be checked by hand with
 * {@code sha256sum -c}). Every file of {@code lib/} (the class path and the 1.x Java runtime) must be listed:
 * a file added there could be loaded by the 1.x JVM.
 */
public final class LegacyManifest {

    /** Suffix of the manifest file, beside the distribution directory. */
    public static final String SUFFIX = ".sha256";
    private static final Logger log = LoggerFactory.getLogger(LegacyManifest.class);
    private static final Pattern LINE = Pattern.compile("([0-9a-f]{64})  (.+)");
    private static final int MAX_REPORTED = 20;

    /** Relative path ({@code /} separators) to expected digest, sorted. */
    private final Map<String, String> digests;
    /**
     * Files whose digest matched, with their attributes at that time: unchanged since, they are not read again
     * (hashing 700 MB takes seconds). Any change of size, modification time, file identity (device and inode)
     * or, on POSIX systems, status change time ({@code unix:ctime}, which a process cannot set back, unlike
     * the modification time) reads them again.
     * <p>
     * Guarantee: a file is trusted without being read again only when the system gives it an identity
     * ({@link BasicFileAttributes#fileKey()}); where it gives none (Windows), every file is hashed again before
     * every launch.
     */
    private final Map<Path, Stamp> verified = new ConcurrentHashMap<>();

    private record Stamp(long size, FileTime modified, Object fileKey, Object changed) {
        static Stamp of(Path file, BasicFileAttributes attributes) {
            return new Stamp(attributes.size(), attributes.lastModifiedTime(), attributes.fileKey(), ctime(file));
        }

        /** Whether this stamp can stand for the file's content: only with a file identity. */
        boolean cacheable() {
            return fileKey != null;
        }

        private static Object ctime(Path file) {
            if (!file.getFileSystem().supportedFileAttributeViews().contains("unix")) {
                return null;
            }
            try {
                return Files.getAttribute(file, "unix:ctime", LinkOption.NOFOLLOW_LINKS);
            } catch (IOException | UnsupportedOperationException | IllegalArgumentException e) {
                return null;
            }
        }
    }

    private LegacyManifest(Map<String, String> digests) {
        this.digests = Collections.unmodifiableMap(digests);
    }

    /** The manifest file of the distribution at {@code home}: {@code <home>.sha256}, in the same directory. */
    public static Path fileFor(Path home) {
        Path name = home.getFileName();
        if (name == null) {
            throw new IllegalArgumentException("No manifest for a root directory: " + home);
        }
        return home.resolveSibling(name + SUFFIX);
    }

    /** The manifest at {@code file}, or empty (logged) when it is missing or malformed. */
    public static Optional<LegacyManifest> read(Path file) {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            return Optional.empty();
        }
        try {
            return Optional.of(parse(Files.readAllLines(file, StandardCharsets.UTF_8)));
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Unusable GazePlay 1.x manifest {}", file, e);
            return Optional.empty();
        }
    }

    /**
     * Parses manifest lines.
     *
     * @throws IllegalArgumentException on a malformed line, an unsafe path ({@code ..}, absolute, {@code \}) or a
     *                                  path listed twice
     */
    static LegacyManifest parse(List<String> lines) {
        Map<String, String> digests = new TreeMap<>();
        int number = 0;
        for (String line : lines) {
            number++;
            if (line.isEmpty()) {
                continue;
            }
            Matcher matcher = LINE.matcher(line);
            if (!matcher.matches() || !isSafeRelativePath(matcher.group(2))) {
                throw new IllegalArgumentException("Malformed manifest line " + number);
            }
            if (digests.put(matcher.group(2), matcher.group(1)) != null) {
                throw new IllegalArgumentException("Path listed twice, line " + number + ": " + matcher.group(2));
            }
        }
        if (digests.isEmpty()) {
            throw new IllegalArgumentException("Empty manifest");
        }
        return new LegacyManifest(digests);
    }

    private static boolean isSafeRelativePath(String path) {
        if (path.startsWith("/") || path.contains("\\") || path.contains(":") || path.endsWith("/")) {
            return false;
        }
        for (String segment : path.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code file} (inside {@code home}) is listed. */
    boolean covers(Path home, Path file) {
        return relative(home, file).map(digests::containsKey).orElse(false);
    }

    /** Listed paths, sorted. */
    List<String> paths() {
        return List.copyOf(digests.keySet());
    }

    /**
     * Checks the whole distribution: every listed file exists, is a regular file and has its digest, and
     * {@code lib/} holds no other file. The first call reads every listed file (about 700 MB for 1.11, a few
     * seconds): call it outside the JavaFX thread. Later calls read again only the files whose size,
     * modification time or identity changed.
     *
     * @return the problems found (empty: the distribution is the one that was packaged)
     */
    public List<String> verify(Path home) {
        List<String> problems = new ArrayList<>(unlistedFiles(home));
        MessageDigest sha256 = sha256();
        byte[] buffer = new byte[1 << 16];
        for (Map.Entry<String, String> entry : digests.entrySet()) {
            Path file = home.resolve(entry.getKey());
            BasicFileAttributes before;
            try {
                before = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            } catch (IOException e) {
                verified.remove(file);
                problems.add("missing: " + entry.getKey());
                continue;
            }
            if (!before.isRegularFile()) {
                verified.remove(file);
                problems.add("missing: " + entry.getKey());
                continue;
            }
            Stamp stamp = Stamp.of(file, before);
            if (stamp.cacheable() && stamp.equals(verified.get(file))) {
                continue;
            }
            verified.remove(file);
            try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                sha256.reset();
                for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
                    sha256.update(buffer, 0, read);
                }
                if (HexFormat.of().formatHex(sha256.digest()).equals(entry.getValue())) {
                    if (stamp.cacheable()) {
                        verified.put(file, stamp);
                    }
                } else {
                    problems.add("modified: " + entry.getKey());
                }
            } catch (IOException e) {
                problems.add("unreadable: " + entry.getKey() + " (" + e.getMessage() + ")");
            }
        }
        return problems;
    }

    /** Files of {@code lib/} (class path, 1.x runtime) that the manifest does not list. Cheap: no file is read. */
    List<String> unlistedFiles(Path home) {
        Path lib = home.resolve("lib");
        if (!Files.isDirectory(lib, LinkOption.NOFOLLOW_LINKS)) {
            return List.of("missing: lib");
        }
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.walk(lib)) {
            files.filter(path -> !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS))
                .map(path -> relative(home, path).orElse(path.toString()))
                .filter(path -> !digests.containsKey(path))
                .sorted()
                .forEach(path -> problems.add("not in the manifest: " + path));
        } catch (IOException | java.io.UncheckedIOException e) {
            problems.add("cannot list lib (" + e.getMessage() + ")");
        }
        return problems;
    }

    /** Logs {@code problems} (the first ones) as the reason why the distribution at {@code home} is not used. */
    static void logProblems(Path home, List<String> problems) {
        log.error("GazePlay 1.x distribution {} differs from the one packaged ({} problem(s)): it is not used",
            home, problems.size());
        problems.stream().limit(MAX_REPORTED).forEach(problem -> log.error("  {}", problem));
        if (problems.size() > MAX_REPORTED) {
            log.error("  ... and {} more", problems.size() - MAX_REPORTED);
        }
    }

    private static Optional<String> relative(Path home, Path file) {
        Path normalized = file.normalize();
        if (!normalized.startsWith(home)) {
            return Optional.empty();
        }
        List<String> segments = new ArrayList<>();
        home.relativize(normalized).forEach(segment -> segments.add(segment.toString()));
        return Optional.of(String.join("/", segments));
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java runtime", e);
        }
    }
}
