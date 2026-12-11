package net.gazeplay.legacy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * An installed v1 distribution ({@code <home>/lib/*.jar}, as produced by the v1 build), used to run the games
 * not ported yet. Only an existing directory containing the v1 core jar is accepted; nothing is downloaded or
 * written.
 *
 * @param home      root of the v1 distribution (the working directory of the v1 games)
 * @param lib       its jar directory
 * @param coreJar   {@code gazeplay-core-*.jar}, which holds the v1 thumbnails
 * @param java      Java executable used to run v1: {@code <home>/lib/jre/bin/java} when the distribution ships one
 *                  (v1 installers), otherwise the one running GazePlay
 */
public record LegacyInstallation(Path home, Path lib, Path coreJar, Path java) {

    private static final Logger log = LoggerFactory.getLogger(LegacyInstallation.class);

    /** The v1 distribution at {@code home}, if it is one. */
    public static Optional<LegacyInstallation> at(Path home) {
        Path root = home.toAbsolutePath().normalize();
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
        return Optional.of(new LegacyInstallation(root, lib, cores.get(0), javaFor(root)));
    }

    private static Path javaFor(Path root) {
        String executable = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")
            ? "java.exe" : "java";
        Path bundled = root.resolve("lib").resolve("jre").resolve("bin").resolve(executable);
        if (Files.isRegularFile(bundled)) {
            return bundled;
        }
        return Path.of(System.getProperty("java.home"), "bin", executable);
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
