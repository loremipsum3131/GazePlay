package net.gazeplay.core.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileSettingsTest {

    @TempDir
    Path home;

    private static Properties load(Path file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
            properties.load(reader);
        }
        return properties;
    }

    @Test
    void eachProfileReadsItsOwnFile() throws IOException {
        Profile leo = Profiles.named(home, "Léo").orElseThrow();
        Files.createDirectories(leo.directory());
        Files.writeString(leo.settingsFile(), "FIXATION_LENGTH=700\nEYE_TRACKER=mouse_control\n");
        Files.writeString(Profiles.defaultProfile(home).settingsFile(), "FIXATION_LENGTH=2500\n");

        AppSettings settings = ProfileSettings.load(leo, Locale.ENGLISH).settings();

        assertThat(settings.game().fixationLength()).isEqualTo(Duration.ofMillis(700));
        assertThat(settings.eyeTracker()).isEqualTo("mouse_control");
        assertThat(ProfileSettings.load(Profiles.defaultProfile(home), Locale.ENGLISH).settings().game().fixationLength())
            .isEqualTo(Duration.ofMillis(2500));
    }

    @Test
    void appliedChangesAreUsedBeforeBeingWritten() {
        ProfileSettings profile = ProfileSettings.load(Profiles.defaultProfile(home), Locale.ENGLISH);

        AppSettings changed = profile.apply(Map.of(SettingKeys.FIXATION_LENGTH, "900", SettingKeys.LANGUAGE, "fra",
            SettingKeys.COUNTRY, "FR", SettingKeys.GAZE_DRIVEN_CURSOR, "keyboard"));

        assertThat(changed.game().fixationLength()).isEqualTo(Duration.ofMillis(900));
        assertThat(changed.game().locale()).isEqualTo(Locale.of("fr", "FR"));
        assertThat(changed.gazeCursor()).isEqualTo(AppSettings.GazeCursor.KEYBOARD);
        assertThat(profile.settings()).isEqualTo(changed);
        assertThat(Profiles.defaultProfile(home).settingsFile()).doesNotExist();
    }

    @Test
    void aNewProfileIsCreatedAsV1CreatesItWithTheFirstChangeOnly() throws IOException {
        Profile newcomer = Profiles.named(home, "Zoé").orElseThrow();
        ProfileSettings profile = ProfileSettings.load(newcomer, Locale.ENGLISH);
        assertThat(profile.settings().filesDirectory()).isEqualTo(newcomer.directory().resolve("files"));
        assertThat(newcomer.directory()).doesNotExist();

        assertThat(profile.save(Map.of(SettingKeys.FIXATION_LENGTH, "1000"))).isTrue();

        Properties written = load(newcomer.settingsFile());
        assertThat(written.getProperty(SettingKeys.USER_NAME)).isEqualTo("Zoé");
        assertThat(written.getProperty(SettingKeys.FILE_DIR)).isEqualTo(newcomer.directory().resolve("files").toString());
        assertThat(written.getProperty(SettingKeys.FIXATION_LENGTH)).isEqualTo("1000");
    }

    @Test
    void anExistingProfileGetsOnlyTheChangedKeys() throws IOException {
        Profile leo = Profiles.named(home, "Léo").orElseThrow();
        Files.createDirectories(leo.directory());
        Files.writeString(leo.settingsFile(), "USER_NAME=Leo\nFAVORITE_GAMES=bubbles\n");

        ProfileSettings.load(leo, Locale.ENGLISH).save(Map.of(SettingKeys.MUSIC_VOLUME, "0.5"));

        Properties written = load(leo.settingsFile());
        assertThat(written.stringPropertyNames()).containsExactlyInAnyOrder("USER_NAME", "FAVORITE_GAMES", "MUSIC_VOLUME");
        assertThat(written.getProperty("FAVORITE_GAMES")).isEqualTo("bubbles");
    }

    @Test
    void theLanguageIsWrittenWithTheV1Code() {
        assertThat(LegacySettingsReader.legacyLanguage(Locale.FRENCH)).isEqualTo("fra");
        assertThat(LegacySettingsReader.legacyLanguage(Locale.CHINESE)).isEqualTo("chn");
        assertThat(LegacySettingsReader.legacyLanguage(Locale.of("vi"))).isEqualTo("vnm");
        assertThat(LegacySettingsReader.legacyLanguage(Locale.of("xx"))).isEqualTo("xx");
    }
}
