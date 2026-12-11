package net.gazeplay.legacy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * An installed v1 distribution ({@code <home>/lib/*.jar}, as produced by the v1 build), used to run the games
 * not ported yet. Only an existing directory containing the v1 core jar is accepted; nothing is downloaded or
 * written. On POSIX systems, a distribution that another account could modify (its files, its folder or the
 * application folder holding its manifest writable by the group or by
 * others, owned by someone else than the user or root) is refused: its programs would run in the user's
 * session.
 * <p>
 * A distribution shipped with the installer comes with a SHA-256 manifest ({@link LegacyManifest}, written at
 * packaging time): it is then required, and {@link #verify()} checks every file against it before each launch.
 * A missing or modified file makes the distribution unusable (logged), never a crash.
 *
 * @param home      root of the v1 distribution (the working directory of the v1 games)
 * @param lib       its jar directory
 * @param coreJar   {@code gazeplay-core-*.jar}, which holds the v1 thumbnails
 * @param java      Java runtime of the distribution, {@code <home>/lib/jre/bin/java} (v1 installers ship it); a
 *                  distribution without it is refused (its libraries need the Java 17 runtime it was built for),
 *                  except in development where {@value #JAVA_PROPERTY} names one
 * @param manifest  SHA-256 manifest of the distribution, empty for an unverified development distribution
 */
public record LegacyInstallation(Path home, Path lib, Path coreJar, Path java, Optional<LegacyManifest> manifest) {

    /** A distribution without manifest (not verified). */
    public LegacyInstallation(Path home, Path lib, Path coreJar, Path java) {
        this(home, lib, coreJar, java, Optional.empty());
    }

    /** Development only: Java runtime for a 1.x distribution built without {@code lib/jre}. */
    public static final String JAVA_PROPERTY = "gazeplay.legacy.java";
    private static final Logger log = LoggerFactory.getLogger(LegacyInstallation.class);

    /**
     * The v1 distribution at {@code home} (an absolute path), if it is one that can be trusted, with its
     * manifest required: the distribution shipped next to the application jars.
     */
    public static Optional<LegacyInstallation> at(Path home) {
        return at(home, true);
    }

    /**
     * The v1 distribution at {@code home} (an absolute path), if it is one that can be trusted. Its manifest
     * ({@link LegacyManifest#fileFor}) is checked when present: it must list the core jar, the Java runtime and
     * every file of {@code lib/}; the digests themselves are checked by {@link #verify()}.
     *
     * @param manifestRequired whether a distribution without manifest is refused (true for the distribution
     *                         shipped with the installer; false for a location given explicitly, in development)
     */
    public static Optional<LegacyInstallation> at(Path home, boolean manifestRequired) {
        if (!home.isAbsolute()) {
            log.warn("Ignored GazePlay 1.x location {}: not an absolute path", home);
            return Optional.empty();
        }
        Path root = home.normalize();
        Path lib = root.resolve("lib");
        if (!Files.isDirectory(lib)) {
            return Optional.empty();
        }
        List<Path> cores = new ArrayList<>();
        try (DirectoryStream<Path> jars = Files.newDirectoryStream(lib, "gazeplay-core-*.jar")) {
            jars.forEach(cores::add);
        } catch (IOException e) {
            log.warn("Cannot read {}", lib, e);
            return Optional.empty();
        }
        if (cores.size() != 1) {
            log.warn("{} is not a v1 distribution: expected one gazeplay-core jar, found {}", lib, cores);
            return Optional.empty();
        }
        Optional<Path> java = javaFor(root);
        if (java.isEmpty()) {
            log.warn("Ignored GazePlay 1.x distribution {}: no Java runtime in lib/jre", root);
            return Optional.empty();
        }
        Path manifestFile = LegacyManifest.fileFor(root);
        Optional<LegacyManifest> manifest = LegacyManifest.read(manifestFile);
        if (manifest.isEmpty() && Files.exists(manifestFile, LinkOption.NOFOLLOW_LINKS)) {
            log.warn("Ignored GazePlay 1.x distribution {}: unusable manifest {}", root, manifestFile);
            return Optional.empty();
        }
        if (manifest.isEmpty() && manifestRequired) {
            log.warn("Ignored GazePlay 1.x distribution {}: no valid manifest {}", root, manifestFile);
            return Optional.empty();
        }
        if (manifest.isEmpty()) {
            log.warn("GazePlay 1.x distribution {} has no manifest: its files are not verified", root);
        }
        LegacyInstallation installation = new LegacyInstallation(root, lib, cores.get(0), java.get(), manifest);
        List<Path> checked = new ArrayList<>(List.of(root, lib, installation.java(), installation.coreJar()));
        // The application folder holds the manifest: whoever can write there could replace it.
        if (root.getParent() != null) {
            checked.add(root.getParent());
        }
        if (manifest.isPresent()) {
            checked.add(manifestFile);
        }
        for (Path path : checked) {
            if (!safelyOwned(path)) {
                log.warn("Ignored GazePlay 1.x distribution {}: {} can be modified by other accounts", root, path);
                return Optional.empty();
            }
        }
        if (manifest.isPresent()) {
            List<String> problems = new ArrayList<>();
            for (Path required : List.of(installation.coreJar(), installation.java())) {
                if (!manifest.get().covers(root, required)) {
                    problems.add("not in the manifest: " + required);
                }
            }
            problems.addAll(manifest.get().unlistedFiles(root));
            if (!problems.isEmpty()) {
                LegacyManifest.logProblems(root, problems);
                return Optional.empty();
            }
        }
        return Optional.of(installation);
    }

    /**
     * Checks every file of the distribution against its manifest (the first call reads about 700 MB: never on
     * the JavaFX thread; see {@link LegacyManifest#verify}). A distribution without manifest has nothing to
     * check.
     *
     * @return the problems found, already logged; empty when the distribution can be used
     */
    public List<String> verify() {
        if (manifest.isEmpty()) {
            return List.of();
        }
        long start = System.nanoTime();
        List<String> problems = manifest.get().verify(home);
        if (problems.isEmpty()) {
            log.info("GazePlay 1.x distribution {} verified ({} files, {} ms)", home, manifest.get().paths().size(),
                (System.nanoTime() - start) / 1_000_000);
        } else {
            LegacyManifest.logProblems(home, problems);
        }
        return problems;
    }

    /**
     * POSIX: owned by the user or root, not writable by others, and writable by the group only when it is the
     * owner's private group (default on Debian/Ubuntu). Other systems: the installer's ACL.
     */
    static boolean safelyOwned(Path path) {
        try {
            if (!Files.getFileStore(path).supportsFileAttributeView("posix")) {
                return true;
            }
            PosixFileAttributes attributes = Files.readAttributes(path, PosixFileAttributes.class);
            Set<PosixFilePermission> permissions = attributes.permissions();
            String owner = attributes.owner().getName();
            boolean ownerOk = owner.equals(System.getProperty("user.name")) || owner.equals("root");
            boolean privateGroup = attributes.group().getName().equals(owner);
            return ownerOk && (privateGroup || !permissions.contains(PosixFilePermission.GROUP_WRITE))
                && !permissions.contains(PosixFilePermission.OTHERS_WRITE);
        } catch (IOException | UnsupportedOperationException e) {
            log.warn("Cannot check the permissions of {}", path, e);
            return false;
        }
    }

    private static Optional<Path> javaFor(Path root) {
        String executable = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")
            ? "java.exe" : "java";
        Path bundled = root.resolve("lib").resolve("jre").resolve("bin").resolve(executable);
        if (Files.isRegularFile(bundled)) {
            return Optional.of(bundled);
        }
        String development = System.getProperty(JAVA_PROPERTY);
        if (development != null && !development.isBlank() && Path.of(development).isAbsolute()
            && Files.isRegularFile(Path.of(development))) {
            log.warn("GazePlay 1.x run by {} ({}: development only)", development, JAVA_PROPERTY);
            return Optional.of(Path.of(development));
        }
        return Optional.empty();
    }

    /** URL of a v1 resource (a thumbnail) inside the core jar. */
    public URL resource(String path) {
        if (path.startsWith("/") || path.contains("..")) {
            throw new IllegalArgumentException("Invalid v1 resource path: " + path);
        }
        try {
            return URI.create("jar:" + coreJar.toUri() + "!/" + path).toURL();
        } catch (MalformedURLException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid v1 resource path: " + path, e);
        }
    }
}
