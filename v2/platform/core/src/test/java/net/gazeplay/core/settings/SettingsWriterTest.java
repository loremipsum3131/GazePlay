package net.gazeplay.core.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SettingsWriterTest {

    @TempDir
    Path home;

    /** A v1 file from the resources of this test, copied to {@code ~/GazePlay/GazePlay.properties}. */
    private Path v1File(String resource) throws IOException {
        Path file = Profiles.defaultProfile(home).settingsFile();
        Files.createDirectories(file.getParent());
        try (InputStream in = getClass().getResourceAsStream(resource)) {
            assertThat(in).as(resource).isNotNull();
            Files.copy(in, file);
        }
        return file;
    }

    private static Properties load(Path file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
            properties.load(reader);
        }
        return properties;
    }

    private static Map<String, String> asMap(Properties properties) {
        Map<String, String> map = new HashMap<>();
        properties.stringPropertyNames().forEach(key -> map.put(key, properties.getProperty(key)));
        return map;
    }

    @ParameterizedTest
    @ValueSource(strings = {"v1-GazePlay.properties", "v1-profile-GazePlay.properties"})
    void aRoundTripChangesOnlyTheGivenKeysAndKeepsEveryOtherOne(String resource) throws IOException {
        Path file = v1File(resource);
        Map<String, String> before = asMap(load(file));
        Map<String, String> changes = Map.of(SettingKeys.FIXATION_LENGTH, "1200", SettingKeys.EYE_TRACKER, "mouse_control",
            SettingKeys.LANGUAGE, "deu", SettingKeys.COUNTRY, "AT", "NEW_V2_KEY", "Zoë 漢");

        assertThat(SettingsWriter.write(Profiles.gazePlayFolder(home), file, changes)).isTrue();

        Map<String, String> expected = new HashMap<>(before);
        expected.putAll(changes);
        assertThat(asMap(load(file))).isEqualTo(expected);
    }

    @Test
    void theFileIsWrittenInTheV1FormatAndReadBackByTheReader() throws IOException {
        Path file = v1File("v1-profile-GazePlay.properties");

        SettingsWriter.write(Profiles.gazePlayFolder(home), file, Map.of(SettingKeys.FIXATION_LENGTH, "800",
            SettingKeys.MUSIC_VOLUME, "0.5"));

        byte[] bytes = Files.readAllBytes(file);
        // Properties.store(OutputStream): only ASCII, other characters as \\u escapes, the v1 comment first.
        for (byte b : bytes) {
            assertThat(b & 0xff).isLessThan(0x80);
        }
        String text = new String(bytes, StandardCharsets.ISO_8859_1);
        assertThat(text).startsWith("#" + SettingsWriter.COMMENT);
        assertThat(text).contains("USER_NAME=L\\u00E9o \\u6F22");
        assertThat(load(file).getProperty(SettingKeys.USER_NAME)).isEqualTo("Léo 漢");
        AppSettings read = LegacySettingsReader.read(file, Locale.ENGLISH);
        assertThat(read.game().fixationLength()).isEqualTo(Duration.ofMillis(800));
        assertThat(read.game().musicVolume()).isEqualTo(0.5);
        assertThat(read.eyeTracker()).isEqualTo("tobii");
        assertThat(read.game().progressBarColor()).isEqualTo("CYAN");
    }

    @Test
    void theV1FileIsBackedUpOnceBeforeTheFirstWrite() throws IOException {
        Path file = v1File("v1-GazePlay.properties");
        byte[] original = Files.readAllBytes(file);
        Path backup = SettingsWriter.backupFile(file);
        assertThat(backup.getFileName()).hasToString("GazePlay.properties.bak");

        SettingsWriter.write(Profiles.gazePlayFolder(home), file, Map.of(SettingKeys.FIXATION_LENGTH, "1000"));
        assertThat(Files.readAllBytes(backup)).isEqualTo(original);

        SettingsWriter.write(Profiles.gazePlayFolder(home), file, Map.of(SettingKeys.FIXATION_LENGTH, "3000"));
        assertThat(Files.readAllBytes(backup)).as("the backup keeps the v1 settings").isEqualTo(original);
        assertThat(load(file).getProperty(SettingKeys.FIXATION_LENGTH)).isEqualTo("3000");
    }

    @Test
    void nothingIsWrittenWhenNoValueChanges() throws IOException {
        Path file = v1File("v1-GazePlay.properties");
        byte[] original = Files.readAllBytes(file);

        assertThat(SettingsWriter.write(Profiles.gazePlayFolder(home), file, Map.of("QUIT_KEY", "Q"))).isFalse();

        assertThat(Files.readAllBytes(file)).isEqualTo(original);
        assertThat(SettingsWriter.backupFile(file)).doesNotExist();
    }

    @Test
    void noTemporaryFileIsLeft() throws IOException {
        Path file = v1File("v1-GazePlay.properties");

        SettingsWriter.write(Profiles.gazePlayFolder(home), file, Map.of(SettingKeys.FIXATION_LENGTH, "1000"));

        try (Stream<Path> files = Files.list(file.getParent())) {
            assertThat(files.map(p -> p.getFileName().toString()))
                .containsExactlyInAnyOrder("GazePlay.properties", "GazePlay.properties.bak");
        }
    }

    @Test
    void aMissingFileIsCreatedWithItsProfileFolderAndNoBackup() throws IOException {
        Path file = Profiles.named(home, "Léo").orElseThrow().settingsFile();

        SettingsWriter.write(Profiles.gazePlayFolder(home), file, Map.of(SettingKeys.USER_NAME, "Léo"));

        assertThat(load(file).getProperty(SettingKeys.USER_NAME)).isEqualTo("Léo");
        assertThat(SettingsWriter.backupFile(file)).doesNotExist();
    }

    @Test
    void aFileThatCannotBeReadIsNeverReplaced() throws IOException {
        Path file = Profiles.defaultProfile(home).settingsFile();
        Files.createDirectories(file.getParent());
        Files.writeString(file, "LANGUAGE=fra\nBROKEN=\\u12\n", StandardCharsets.ISO_8859_1);
        byte[] original = Files.readAllBytes(file);

        assertThatThrownBy(() -> SettingsWriter.write(Profiles.gazePlayFolder(home), file,
            Map.of(SettingKeys.FIXATION_LENGTH, "1000"))).isInstanceOf(IOException.class);

        assertThat(Files.readAllBytes(file)).isEqualTo(original);
    }

    @Test
    void aFileOutsideTheGazePlayFolderIsRefused() {
        Path folder = Profiles.gazePlayFolder(home);
        for (Path outside : new Path[] {home.resolve("GazePlay.properties"),
            folder.resolve("profiles/../../evil.properties"), folder}) {
            assertThatThrownBy(() -> SettingsWriter.write(folder, outside, Map.of("A", "b")))
                .as(outside.toString()).isInstanceOf(IOException.class);
        }
        assertThat(home.resolve("GazePlay.properties")).doesNotExist();
        assertThat(home.resolve("evil.properties")).doesNotExist();
    }

    @Test
    void aLinkLeadingOutsideTheGazePlayFolderIsRefused() throws IOException {
        Path folder = Profiles.gazePlayFolder(home);
        Path elsewhere = Files.createDirectories(home.resolve("elsewhere"));
        Files.createDirectories(folder.resolve("profiles"));
        try {
            Files.createSymbolicLink(folder.resolve("profiles").resolve("linked"), elsewhere);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system (Windows without the privilege)
        }

        assertThatThrownBy(() -> SettingsWriter.write(folder, folder.resolve("profiles/linked/GazePlay.properties"),
            Map.of("A", "b"))).isInstanceOf(IOException.class);
        assertThat(elsewhere.resolve("GazePlay.properties")).doesNotExist();
    }

    /** The folders of a new profile are never created through a link (checked before creating them). */
    @Test
    void noFolderIsCreatedThroughALinkLeadingOutside() throws IOException {
        Path folder = Profiles.gazePlayFolder(home);
        Path elsewhere = Files.createDirectories(home.resolve("elsewhere"));
        Files.createDirectories(folder);
        try {
            Files.createSymbolicLink(folder.resolve("profiles"), elsewhere);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system (Windows without the privilege)
        }

        assertThatThrownBy(() -> SettingsWriter.write(folder, folder.resolve("profiles/new/GazePlay.properties"),
            Map.of("A", "b"))).isInstanceOf(IOException.class);
        assertThat(elsewhere.resolve("new")).doesNotExist();
    }
}
