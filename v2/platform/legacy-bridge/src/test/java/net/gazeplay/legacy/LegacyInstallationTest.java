package net.gazeplay.legacy;

import net.gazeplay.sdk.GameCategory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LegacyInstallationTest {

    /** The application folder, private like an installed one (the temporary root is writable by everyone). */
    @TempDir
    Path application;
    Path home;

    @org.junit.jupiter.api.BeforeEach
    void distributionFolder() throws IOException {
        home = Files.createDirectory(application.resolve("legacy"));
    }

    @Test
    void aDirectoryWithoutTheV1CoreJarOrItsRuntimeIsNotAnInstallation() throws IOException {
        assertThat(LegacyInstallation.at(home)).isEmpty();
        Path lib = Files.createDirectories(home.resolve("lib"));
        assertThat(LegacyInstallation.at(home)).isEmpty();
        Files.writeString(lib.resolve("gazeplay-core-1.jar"), "");
        assertThat(LegacyInstallation.at(home)).as("no lib/jre").isEmpty();
        assertThat(LegacyInstallation.at(Path.of("relative/legacy"))).isEmpty();
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledOnOs({org.junit.jupiter.api.condition.OS.LINUX,
        org.junit.jupiter.api.condition.OS.MAC})
    void aDistributionOtherAccountsCanModifyIsRefused() throws IOException {
        Path lib = Files.createDirectories(home.resolve("lib"));
        Files.writeString(lib.resolve("gazeplay-core-1.jar"), "");
        Path java = Files.createDirectories(lib.resolve("jre/bin")).resolve("java");
        Files.writeString(java, "");
        assertThat(LegacyInstallation.at(home, false)).isPresent();

        Files.setPosixFilePermissions(lib, PosixFilePermissions.fromString("rwxrwxrwx"));

        assertThat(LegacyInstallation.at(home, false)).isEmpty();
    }

    @Test
    void findsTheThumbnailsInTheCoreJarAndPrefersTheBundledRuntime() throws IOException {
        Path lib = Files.createDirectories(home.resolve("lib"));
        Path core = lib.resolve("gazeplay-core-1.11.9.jar");
        try (OutputStream file = Files.newOutputStream(core); JarOutputStream jar = new JarOutputStream(file)) {
            jar.putNextEntry(new ZipEntry("data/common/Thumbnails/ninja.png"));
            jar.write("png".getBytes(StandardCharsets.UTF_8));
            jar.closeEntry();
        }
        Path java = Files.createDirectories(lib.resolve("jre/bin")).resolve(
            System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java");
        Files.writeString(java, "");

        LegacyInstallation installation = LegacyInstallation.at(home, false).orElseThrow();

        assertThat(installation.java()).isEqualTo(java);
        assertThat(installation.manifest()).as("development distribution: not verified").isEmpty();
        assertThat(installation.verify()).isEmpty();
        assertThat(LegacyInstallation.at(home)).as("the shipped distribution needs its manifest").isEmpty();
        try (var in = installation.resource("data/common/Thumbnails/ninja.png").openStream()) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("png");
        }
        assertThatThrownBy(() -> installation.resource("../secret")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theCommandIsTheV1ChildProcessCommandAsAnArgumentList() {
        LegacyInstallation installation = new LegacyInstallation(home, home.resolve("lib"),
            home.resolve("lib/gazeplay-core.jar"), Path.of("/opt/java/bin/java"));
        LegacyGame game = new LegacyGame("Math101: Addition", GameCategory.LOGIC_MATHS, "data/m.png", 0, 0);

        List<String> command = LegacyLaunch.command(installation, game, null, null, Path.of("/home/someone"), 0, 0);

        assertThat(command.get(0)).isEqualTo("/opt/java/bin/java");
        assertThat(command).contains("-Duser.home=/home/someone", LegacyLaunch.MAIN_CLASS, "--default-user")
            .endsWith("--game", "Math101: Addition");
        assertThat(command).doesNotContain("-Xmx1g"); // v1 children run with the default heap
        String variant = "EnumGameVariant:net.gazeplay.games.math101.MathGameType:ADDITION";
        assertThat(LegacyLaunch.command(installation, game, variant, "Léa", Path.of("/h"), 1280, 800))
            .endsWith("--user", "Léa", "--game", "Math101: Addition", "--variant", variant,
                "--height", "800", "--width", "1280");
    }

    @Test
    void rejectsVariantsAndProfilesV1CouldNotHaveWritten() {
        LegacyInstallation installation = new LegacyInstallation(home, home.resolve("lib"),
            home.resolve("lib/gazeplay-core.jar"), Path.of("/opt/java/bin/java"));
        LegacyGame game = new LegacyGame("Ninja", GameCategory.ACTION_REACTION, "data/n.png", 0, 0);

        assertThat(LegacyLaunch.isValidVariant("EnumGameVariant:net.gazeplay.games.ninja.NinjaGameVariant:RANDOM"))
            .isTrue();
        assertThat(LegacyLaunch.isValidVariant("DimensionGameVariant:3:4")).isTrue();
        // v1 initialises the named class: only the game packages.
        assertThat(LegacyLaunch.isValidVariant("EnumGameVariant:org.evil.Payload:X")).isFalse();
        assertThat(LegacyLaunch.isValidUser("Léa Martin")).isTrue();
        assertThat(LegacyLaunch.isValidUser("../../etc")).isFalse();
        assertThat(LegacyLaunch.isValidUser("--game")).isFalse();
        // Same rules as the profiles of the core: no superscript digit, no Windows device, no trailing dot.
        assertThat(LegacyLaunch.isValidUser("Zoé 2")).isTrue();
        assertThat(LegacyLaunch.isValidUser("COM¹")).isFalse();
        assertThat(LegacyLaunch.isValidUser("LPT²")).isFalse();
        assertThat(LegacyLaunch.isValidUser("con.txt")).isFalse();
        assertThat(LegacyLaunch.isValidUser("Léa.")).isFalse();
        assertThatThrownBy(() -> LegacyLaunch.command(installation, game, null, "a/b", Path.of("/h"), 0, 0))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theEnvironmentCarriesUserHomeAndSeparatesTheTobiiLibrariesOnWindows() {
        java.util.Map<String, String> environment = new java.util.HashMap<>(java.util.Map.of(
            "JAVA_TOOL_OPTIONS", "-javaagent:evil.jar", "_JAVA_OPTIONS", "-Xmx1m",
            "LocalAppData", "C:\\Users\\lea\\AppData\\Local", "PATH", "x"));

        LegacyLaunch.environment(environment, Path.of("/tmp/gp-home"), true);

        assertThat(environment).doesNotContainKeys("_JAVA_OPTIONS", "LocalAppData")
            .containsEntry("JAVA_TOOL_OPTIONS", "-Duser.home=/tmp/gp-home")
            .containsEntry("LOCALAPPDATA", "C:\\Users\\lea\\AppData\\Local\\GazePlay\\legacy-tobii")
            .containsEntry("PATH", "x");

        java.util.Map<String, String> spaces = new java.util.HashMap<>();
        LegacyLaunch.environment(spaces, Path.of("/home/jean dupont"), false);
        assertThat(spaces).doesNotContainKey("JAVA_TOOL_OPTIONS");
    }
}
