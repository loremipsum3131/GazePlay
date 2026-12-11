package net.gazeplay.legacy;

import net.gazeplay.sdk.GameCategory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LegacyInstallationTest {

    @TempDir
    Path home;

    @Test
    void aDirectoryWithoutTheV1CoreJarIsNotAnInstallation() throws IOException {
        assertThat(LegacyInstallation.at(home)).isEmpty();
        Files.createDirectories(home.resolve("lib"));
        assertThat(LegacyInstallation.at(home)).isEmpty();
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

        LegacyInstallation installation = LegacyInstallation.at(home).orElseThrow();

        assertThat(installation.java()).isEqualTo(java);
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

        List<String> command = LegacyLaunch.command(installation, game, null, null, Path.of("/home/someone"));

        assertThat(command.get(0)).isEqualTo("/opt/java/bin/java");
        assertThat(command).contains("-Duser.home=/home/someone", LegacyLaunch.MAIN_CLASS, "--default-user")
            .endsWith("--game", "Math101: Addition");
        assertThat(LegacyLaunch.command(installation, game, "EnumGameVariant:x:EASY", "Léa", Path.of("/h")))
            .endsWith("--user", "Léa", "--game", "Math101: Addition", "--variant", "EnumGameVariant:x:EASY");
    }
}
