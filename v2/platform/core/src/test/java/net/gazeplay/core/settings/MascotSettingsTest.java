package net.gazeplay.core.settings;

import net.gazeplay.sdk.mascot.MascotPreferences;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/** The mascot preferences of a profile (ADR-0016): v2-only keys, read with defaults, written and read back. */
class MascotSettingsTest {

    @TempDir
    Path home;

    @Test
    void missingOrInvalidKeysGiveTheDefaults() {
        assertThat(MascotSettings.read(new Properties())).isEqualTo(MascotPreferences.DEFAULT);
        Properties invalid = new Properties();
        invalid.setProperty(SettingKeys.MASCOT_ENABLED, "maybe");
        invalid.setProperty(SettingKeys.MASCOT_COLOR, "url(#x)");
        invalid.setProperty(SettingKeys.MASCOT_SIZE, "big");
        invalid.setProperty(SettingKeys.MASCOT_HALO, "1");
        assertThat(MascotSettings.read(invalid)).isEqualTo(MascotPreferences.DEFAULT);
    }

    @Test
    void valuesAreReadAndSizesClamped() {
        Properties p = new Properties();
        p.setProperty(SettingKeys.MASCOT_ENABLED, "FALSE");
        p.setProperty(SettingKeys.MASCOT_COLOR, " #19bbd0 ");
        p.setProperty(SettingKeys.MASCOT_SIZE, "900");
        p.setProperty(SettingKeys.MASCOT_HALO, "true");
        p.setProperty(SettingKeys.MASCOT_HIGH_CONTRAST, "true");
        p.setProperty(SettingKeys.MASCOT_REDUCED_MOTION, "true");
        assertThat(MascotSettings.read(p))
            .isEqualTo(new MascotPreferences(false, "#19BBD0", MascotPreferences.MAX_SIZE, true, true, true));
    }

    @Test
    void theGreetingIsOffByDefaultAndItsNameIsReadBackButNeverAControlCharacter() throws IOException {
        assertThat(MascotPreferences.DEFAULT.greeting()).isFalse();
        assertThat(MascotPreferences.DEFAULT.greetingName()).isEmpty();
        Properties p = new Properties();
        p.setProperty(SettingKeys.MASCOT_GREETING, "true");
        p.setProperty(SettingKeys.MASCOT_GREETING_NAME, "  Zoé ");
        MascotPreferences read = MascotSettings.read(p);
        assertThat(read.greeting()).isTrue();
        assertThat(read.greetingName()).isEqualTo("Zoé");
        assertThat(read.nameToGreet("Léo")).isEqualTo("Zoé");
        assertThat(read.withGreetingName("").nameToGreet("Léo")).as("USER_NAME by default").isEqualTo("Léo");
        assertThat(read.withGreetingName("").nameToGreet("")).isEmpty();
        p.setProperty(SettingKeys.MASCOT_GREETING_NAME, "Zo\u0007é");
        assertThat(MascotSettings.read(p).greetingName()).isEmpty();

        Profile alex = Profiles.named(home, "Alex").orElseThrow();
        Files.createDirectories(alex.directory());
        ProfileSettings profile = ProfileSettings.load(alex, Locale.FRENCH);
        MascotPreferences chosen = MascotPreferences.DEFAULT.withGreeting(true).withGreetingName("Alex");
        profile.apply(MascotSettings.keys(chosen));
        profile.save(MascotSettings.keys(chosen));
        assertThat(ProfileSettings.load(alex, Locale.FRENCH).settings().game().mascot()).isEqualTo(chosen);
    }

    /** Written by the studio in the profile's file, read back after a restart; v1 keys untouched, backup made. */
    @Test
    void preferencesSurviveARestartAndKeepTheV1Keys() throws IOException {
        Profile leo = Profiles.named(home, "Leo").orElseThrow();
        Files.createDirectories(leo.directory());
        Files.writeString(leo.settingsFile(), "FIXATION_LENGTH=700\nEYE_TRACKER=tobii\nUNKNOWN_V1_KEY=kept\n");
        MascotPreferences chosen = new MascotPreferences(true, "#9254D5", 150, true, false, true);

        ProfileSettings profile = ProfileSettings.load(leo, Locale.FRENCH);
        AppSettings applied = profile.apply(MascotSettings.keys(chosen));
        assertThat(applied.game().mascot()).isEqualTo(chosen);
        assertThat(profile.save(MascotSettings.keys(chosen))).isTrue();

        ProfileSettings restarted = ProfileSettings.load(leo, Locale.FRENCH);
        assertThat(restarted.settings().game().mascot()).isEqualTo(chosen);
        assertThat(restarted.settings().game().fixationLength().toMillis()).isEqualTo(700);
        Properties written = new Properties();
        try (Reader reader = Files.newBufferedReader(leo.settingsFile(), StandardCharsets.ISO_8859_1)) {
            written.load(reader);
        }
        assertThat(written.getProperty("EYE_TRACKER")).isEqualTo("tobii");
        assertThat(written.getProperty("UNKNOWN_V1_KEY")).isEqualTo("kept");
        assertThat(written.getProperty(SettingKeys.MASCOT_COLOR)).isEqualTo("#9254D5");
        assertThat(written.getProperty(SettingKeys.MASCOT_SIZE)).isEqualTo("150");
        assertThat(SettingsWriter.backupFile(leo.settingsFile())).exists();
        // Other profiles keep their own (default) preferences.
        assertThat(ProfileSettings.load(Profiles.defaultProfile(home), Locale.FRENCH).settings().game().mascot())
            .isEqualTo(MascotPreferences.DEFAULT);
    }
}
