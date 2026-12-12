package net.gazeplay.app;

import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.settings.LegacySettingsReader;
import net.gazeplay.core.settings.Profile;
import net.gazeplay.core.settings.ProfileSettings;
import net.gazeplay.core.settings.Profiles;
import net.gazeplay.legacy.LegacyLaunch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ProfilesStartupTest {

    @TempDir
    Path home;

    private List<Profile> someProfiles() {
        return List.of(Profiles.named(home, "Léo").orElseThrow());
    }

    @Test
    void withoutNamedProfilesTheDefaultProfileIsUsedWithoutAsking() {
        StartupProfile startup = StartupProfile.resolve(home, null, false, List.of());

        assertThat(startup.ask()).isFalse();
        assertThat(startup.profile()).contains(Profiles.defaultProfile(home));
    }

    @Test
    void withNamedProfilesThePlayerChooses() {
        assertThat(StartupProfile.resolve(home, null, false, someProfiles()).ask()).isTrue();
    }

    @Test
    void userChoosesTheProfileWithoutAsking() {
        StartupProfile startup = StartupProfile.resolve(home, "Léo", false, someProfiles());

        assertThat(startup.ask()).isFalse();
        assertThat(startup.profile().orElseThrow().name()).isEqualTo("Léo");
    }

    @Test
    void defaultUserWinsOverUserAsInV1() {
        StartupProfile startup = StartupProfile.resolve(home, "Léo", true, someProfiles());

        assertThat(startup.profile()).contains(Profiles.defaultProfile(home));
    }

    @Test
    void anInvalidUserNameGivesTheDefaultProfileAndIsReported() {
        StartupProfile startup = StartupProfile.resolve(home, "../../etc", false, someProfiles());

        assertThat(startup.ask()).isFalse();
        assertThat(startup.profile()).contains(Profiles.defaultProfile(home));
        assertThat(startup.invalidUser()).isEqualTo("../../etc");
        assertThat(startup.invalidReason()).isEqualTo(Profiles.NameProblem.FIRST_CHARACTER);
    }

    @Test
    void theReasonOfARefusedUserIsExact() {
        assertThat(StartupProfile.resolve(home, "CON", false, List.of()).invalidReason())
            .isEqualTo(Profiles.NameProblem.WINDOWS_DEVICE);
        assertThat(StartupProfile.resolve(home, "a/b", false, List.of()).invalidReason())
            .isEqualTo(Profiles.NameProblem.CHARACTERS);
    }

    /** As in v1: {@code --user} names a profile folder that is a link to another disk (its Tobii setting). */
    @Test
    void userChoosesALinkedProfile() throws IOException {
        Path target = Files.createDirectories(home.resolve("other-disk/Tobii user"));
        Files.writeString(target.resolve(Profiles.SETTINGS_FILE), "EYE_TRACKER=tobii\n");
        Path profiles = Files.createDirectories(Profiles.profilesFolder(home));
        try {
            Files.createSymbolicLink(profiles.resolve("Tobii user"), target);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system
        }

        StartupProfile startup = StartupProfile.resolve(home, "Tobii user", false, Profiles.list(home));

        assertThat(startup.ask()).isFalse();
        assertThat(startup.invalidUser()).isNull();
        Profile profile = startup.profile().orElseThrow();
        assertThat(profile.name()).isEqualTo("Tobii user");
        assertThat(ProfileSettings.load(profile, Locale.ENGLISH).settings().eyeTracker()).isEqualTo("tobii");
    }

    /** A profile accepted by v2 is passed as is to the GazePlay 1.x games. */
    @ParameterizedTest
    @ValueSource(strings = {"Léo", "Marie-Anne", "Tom (2)", "d'Artagnan", "_test", "J.B", "漢字", "../x", "a/b", "CON",
        "Léo.", ".hidden", "a\nb"})
    void everyProfileNameAcceptedHereIsAcceptedByTheBridge(String name) {
        if (Profiles.isValidName(name)) {
            assertThat(LegacyLaunch.isValidUser(name)).isTrue();
        }
    }

    @Test
    void onlyTobiiOpensAnotherSource() {
        assertThat(GazePlayApplication.sameTracker("tobii", " TOBII ")).isTrue();
        assertThat(GazePlayApplication.sameTracker("mouse_control", "eyetribe")).isTrue();
        assertThat(GazePlayApplication.sameTracker("mouse_control", "tobii")).isFalse();
    }

    @Test
    void theFormWritesOnlyTheFieldsChanged() {
        AtomicReference<String> fixation = new AtomicReference<>("2000");
        AtomicReference<Map<String, String>> language = new AtomicReference<>(Map.of("LANGUAGE", "fra", "COUNTRY", "FR"));
        SettingsForm form = new SettingsForm();
        form.track(() -> Map.of("FIXATION_LENGTH", fixation.get()));
        form.track(language::get);
        form.snapshot();
        assertThat(form.changes()).isEmpty();

        language.set(Map.of("LANGUAGE", "eng", "COUNTRY", "GB"));
        assertThat(form.changes()).containsExactlyInAnyOrderEntriesOf(Map.of("LANGUAGE", "eng", "COUNTRY", "GB"));

        fixation.set("900");
        language.set(Map.of("LANGUAGE", "fra", "COUNTRY", "FR"));
        assertThat(form.changes()).containsExactlyEntriesOf(Map.of("FIXATION_LENGTH", "900"));
    }

    @Test
    void everyLanguageOfferedIsReadBackAsItself() {
        for (SettingsScreen.Language language : SettingsScreen.LANGUAGES) {
            Properties properties = new Properties();
            properties.putAll(language.keys());
            Locale locale = LegacySettingsReader.fromProperties(properties, Locale.ROOT, home).game().locale();

            assertThat(locale).as(language.name()).isNotEqualTo(Locale.ROOT);
            assertThat(SettingsScreen.languageOf(locale)).as(language.name()).isEqualTo(language);
        }
    }

    @Test
    void theTrackerChoicesHideTobiiOnMacOsAndKeepAnotherConfiguredTracker() {
        assertThat(SettingsScreen.trackerChoices("tobii", false)).containsExactly("mouse_control", "tobii");
        assertThat(SettingsScreen.trackerChoices("tobii", true)).containsExactly("mouse_control");
        assertThat(SettingsScreen.trackerChoices("eyetribe", false)).containsExactly("mouse_control", "tobii", "eyetribe");
    }

    @Test
    void valuesAreWrittenAsV1WritesThem() {
        assertThat(SettingsScreen.fixationMillis(1.5)).isEqualTo("1500");
        assertThat(SettingsScreen.fixationMillis(0.1)).isEqualTo("100");
        assertThat(SettingsScreen.decimal(0.25)).isEqualTo("0.25");
        assertThat(SettingsScreen.decimal(1.8360655737704916)).isEqualTo("1.84");
        assertThat(SettingsScreen.decimal(1)).isEqualTo("1.0");
        for (AppSettings.GazeCursor value : AppSettings.GazeCursor.values()) {
            assertThat(AppSettings.GazeCursor.parse(SettingsScreen.gazeCursorValue(value))).isEqualTo(value);
        }
    }
}
