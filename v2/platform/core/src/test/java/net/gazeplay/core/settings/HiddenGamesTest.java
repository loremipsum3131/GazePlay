package net.gazeplay.core.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** {@code HIDDEN_GAMES}: games left out of the home screen. */
class HiddenGamesTest {

    @TempDir
    Path home;

    @Test
    void missingOrBlankHidesNothing() {
        assertThat(HiddenGames.parse(null)).isEqualTo(HiddenGames.NONE);
        assertThat(HiddenGames.parse("  ")).isEqualTo(HiddenGames.NONE);
        assertThat(HiddenGames.NONE.hides("bubbles")).isFalse();
        assertThat(HiddenGames.NONE.value()).isEmpty();
    }

    @Test
    void parsesCommaSeparatedIdsDroppingBlanksAndDuplicates() {
        HiddenGames hidden = HiddenGames.parse(" ninja ,, moles,ninja,");
        assertThat(hidden.ids()).containsExactly("ninja", "moles");
        assertThat(hidden.hides("ninja")).isTrue();
        assertThat(hidden.hides("bubbles")).isFalse();
        assertThat(hidden.value()).isEqualTo("ninja,moles");
    }

    @Test
    void anIdWithACommaIsNeverWritten() {
        assertThat(HiddenGames.of(List.of("a,b", "dice")).value()).isEqualTo("dice");
    }

    @Test
    void aV1FileHidesNothingAndTheKeyIsReadAndWritten() throws IOException {
        Profile leo = Profiles.named(home, "Leo").orElseThrow();
        Files.createDirectories(leo.directory());
        Files.writeString(leo.settingsFile(), "EYE_TRACKER=tobii\nFAVORITE_GAMES=Ninja\n");
        ProfileSettings settings = ProfileSettings.load(leo, Locale.ENGLISH);
        assertThat(settings.settings().hiddenGames()).isEqualTo(HiddenGames.NONE);

        Map<String, String> changes = Map.of(SettingKeys.HIDDEN_GAMES, "ninja,dice");
        assertThat(settings.apply(changes).hiddenGames().ids()).containsExactly("ninja", "dice");
        settings.save(changes);

        AppSettings read = ProfileSettings.load(leo, Locale.ENGLISH).settings();
        assertThat(read.hiddenGames().ids()).containsExactly("ninja", "dice");
        assertThat(read.eyeTracker()).isEqualTo("tobii");
        assertThat(Files.readString(leo.settingsFile())).contains("FAVORITE_GAMES=Ninja");
    }
}
