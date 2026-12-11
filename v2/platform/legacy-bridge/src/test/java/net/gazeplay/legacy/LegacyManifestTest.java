package net.gazeplay.legacy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LegacyManifestTest {

    private static final String JAVA = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";

    @TempDir
    Path directory;
    Path home;

    @BeforeEach
    void distribution() throws IOException {
        home = Files.createDirectories(directory.resolve("legacy"));
        Path lib = Files.createDirectories(home.resolve("lib"));
        Files.writeString(lib.resolve("gazeplay-core-1.11.9.jar"), "core");
        Files.writeString(lib.resolve("gazeplay-games-1.11.9.jar"), "games");
        Files.writeString(Files.createDirectories(lib.resolve("jre/bin")).resolve(JAVA), "java");
        Files.writeString(Files.createDirectories(lib.resolve("jre/lib")).resolve("modules"), "modules");
        Files.writeString(Files.createDirectories(home.resolve("bin")).resolve("gazeplay-linux.sh"), "sh");
    }

    /** What the packaging task writes: every file of the distribution, sha256sum format, sorted. */
    private void writeManifest() throws IOException {
        List<String> lines = new ArrayList<>();
        try (Stream<Path> files = Files.walk(home)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                lines.add(sha256(Files.readAllBytes(file)) + "  "
                    + home.relativize(file).toString().replace('\\', '/'));
            }
        }
        Files.write(LegacyManifest.fileFor(home), lines, StandardCharsets.UTF_8);
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void theManifestIsBesideTheDistribution() {
        assertThat(LegacyManifest.fileFor(home)).isEqualTo(directory.resolve("legacy.sha256"));
    }

    @Test
    void anUnchangedDistributionIsVerifiedAndUsable() throws IOException {
        writeManifest();

        LegacyInstallation installation = LegacyInstallation.at(home).orElseThrow();

        assertThat(installation.manifest()).isPresent();
        assertThat(installation.verify()).isEmpty();
    }

    @Test
    void aModifiedOrMissingFileMakesTheDistributionUnusableAtLaunch() throws IOException {
        writeManifest();
        LegacyInstallation installation = LegacyInstallation.at(home).orElseThrow();

        Files.writeString(home.resolve("lib/gazeplay-games-1.11.9.jar"), "patched");
        Files.delete(home.resolve("lib/jre/lib/modules"));

        assertThat(installation.verify()).containsExactlyInAnyOrder(
            "modified: lib/gazeplay-games-1.11.9.jar", "missing: lib/jre/lib/modules");
        assertThatThrownBy(() -> LegacyLaunch.start(installation, List.of("never-started"), directory))
            .isInstanceOf(IOException.class).hasMessageContaining("differs from its manifest");
    }

    @Test
    void aFileModifiedAfterASuccessfulCheckIsFoundAtTheNextOne() throws IOException {
        writeManifest();
        LegacyInstallation installation = LegacyInstallation.at(home).orElseThrow();
        assertThat(installation.verify()).isEmpty();
        assertThat(installation.verify()).as("unchanged files are not read again").isEmpty();

        Files.writeString(home.resolve("lib/gazeplay-games-1.11.9.jar"), "games, patched");

        assertThat(installation.verify()).containsExactly("modified: lib/gazeplay-games-1.11.9.jar");
        Files.writeString(home.resolve("lib/gazeplay-games-1.11.9.jar"), "games");
        assertThat(installation.verify()).as("restored").isEmpty();
    }

    /** POSIX: the status change time, which no process can set back, reveals a same-size rewrite. */
    @Test
    void aRewriteThatKeepsTheSizeAndTheModificationTimeIsFound() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(
            home.getFileSystem().supportedFileAttributeViews().contains("unix"), "unix:ctime");
        writeManifest();
        LegacyInstallation installation = LegacyInstallation.at(home).orElseThrow();
        assertThat(installation.verify()).isEmpty();
        Path games = home.resolve("lib/gazeplay-games-1.11.9.jar");
        var modified = Files.getLastModifiedTime(games);
        Thread.sleep(20);

        Files.writeString(games, "gamez");
        Files.setLastModifiedTime(games, modified);

        assertThat(installation.verify()).containsExactly("modified: lib/gazeplay-games-1.11.9.jar");
    }

    @Test
    void theApplicationFolderHoldingTheManifestMustNotBeWritableByOthers() throws IOException {
        org.junit.jupiter.api.Assumptions.assumeTrue(
            home.getFileSystem().supportedFileAttributeViews().contains("posix"), "POSIX permissions");
        writeManifest();
        var permissions = Files.getPosixFilePermissions(directory);
        try {
            Files.setPosixFilePermissions(directory, java.nio.file.attribute.PosixFilePermissions.fromString("rwxrwxrwx"));

            assertThat(LegacyInstallation.at(home)).isEmpty();
        } finally {
            Files.setPosixFilePermissions(directory, permissions);
        }
    }

    @Test
    void theRuntimeAndTheCoreJarAreVerified() throws IOException {
        writeManifest();
        LegacyInstallation installation = LegacyInstallation.at(home).orElseThrow();

        Files.writeString(installation.java(), "evil");
        assertThat(installation.verify()).containsExactly("modified: lib/jre/bin/" + JAVA);

        // The manifest is read once, when the distribution is located: rewriting it afterwards changes nothing.
        writeManifest();
        assertThat(installation.verify()).containsExactly("modified: lib/jre/bin/" + JAVA);
        LegacyInstallation again = LegacyInstallation.at(home).orElseThrow();
        Files.writeString(again.coreJar(), "evil");
        assertThat(again.verify()).containsExactly("modified: lib/gazeplay-core-1.11.9.jar");
    }

    @Test
    void aFileAddedToTheClassPathOrTheRuntimeIsRefused() throws IOException {
        writeManifest();
        Files.writeString(home.resolve("lib/extra.jar"), "added");

        assertThat(LegacyInstallation.at(home)).as("checked at start-up, without reading the files").isEmpty();

        Files.delete(home.resolve("lib/extra.jar"));
        LegacyInstallation installation = LegacyInstallation.at(home).orElseThrow();
        Files.writeString(home.resolve("lib/jre/lib/added.so"), "added");
        assertThat(installation.verify()).containsExactly("not in the manifest: lib/jre/lib/added.so");
    }

    @Test
    void filesOutsideLibMayBeAddedButListedOnesAreStillChecked() throws IOException {
        writeManifest();
        Files.writeString(home.resolve("bin/notes.txt"), "user notes");
        LegacyInstallation installation = LegacyInstallation.at(home).orElseThrow();
        assertThat(installation.verify()).isEmpty();

        Files.writeString(home.resolve("bin/gazeplay-linux.sh"), "changed");
        assertThat(installation.verify()).containsExactly("modified: bin/gazeplay-linux.sh");
    }

    @Test
    void aManifestThatDoesNotListTheCoreJarIsRefused() throws IOException {
        writeManifest();
        Path manifest = LegacyManifest.fileFor(home);
        Files.write(manifest, Files.readAllLines(manifest).stream()
            .filter(line -> !line.endsWith("/gazeplay-core-1.11.9.jar")).toList());

        assertThat(LegacyInstallation.at(home)).isEmpty();
        assertThat(LegacyInstallation.at(home, false)).as("a manifest, once there, is always checked").isEmpty();
    }

    @Test
    void anEmptyOrMalformedManifestIsRefused() throws IOException {
        Path manifest = LegacyManifest.fileFor(home);
        Files.writeString(manifest, "");
        assertThat(LegacyInstallation.at(home)).isEmpty();
        Files.writeString(manifest, "not a digest  lib/x.jar\n");
        assertThat(LegacyInstallation.at(home)).isEmpty();
        assertThat(LegacyInstallation.at(home, false)).as("a manifest, once there, is always checked").isEmpty();
        Files.delete(manifest);
        assertThat(LegacyInstallation.at(home, false)).as("explicit location without manifest").isPresent();
    }

    @Test
    void unsafePathsAndDuplicatesAreRejected() {
        String digest = "a".repeat(64);
        for (String path : List.of("../outside.jar", "/etc/passwd", "lib/../../x", "lib\\x.jar", "C:/x", "lib//x",
            "lib/./x", "lib/")) {
            assertThatThrownBy(() -> LegacyManifest.parse(List.of(digest + "  " + path)))
                .as(path).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> LegacyManifest.parse(List.of(digest + "  lib/a.jar", digest + "  lib/a.jar")))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LegacyManifest.parse(List.of("A".repeat(64) + "  lib/a.jar")))
            .as("lower case only, as written by the build").isInstanceOf(IllegalArgumentException.class);
        assertThat(LegacyManifest.parse(List.of(digest + "  lib/jre/bin/java", "")).paths())
            .containsExactly("lib/jre/bin/java");
    }
}
