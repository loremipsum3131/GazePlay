package net.gazeplay.app;

import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.HiddenGames;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** The list of games to show of the settings screen ({@code HIDDEN_GAMES}). */
class ShownGamesSettingTest {

    @Test
    void writesTheUntickedGamesAndKeepsTheHiddenGamesNotListed() {
        HiddenGames before = HiddenGames.parse("removed,ninja");
        List<String> listed = List.of("bubbles", "ninja", "moles");

        assertThat(SettingsScreen.hiddenValue(before, listed, List.of("moles"))).isEqualTo("removed,moles");
        assertThat(SettingsScreen.hiddenValue(before, listed, List.of())).isEqualTo("removed");
        assertThat(SettingsScreen.hiddenValue(HiddenGames.NONE, listed, List.of())).isEmpty();
    }

    @Test
    void textsExistInEnglishAndFrench() {
        for (Locale locale : List.of(Locale.ENGLISH, Locale.FRENCH)) {
            BundleTranslations texts = BundleTranslations.load(ShownGamesSettingTest.class.getClassLoader(), locale,
                BundleTranslations.COMMON_BUNDLE);
            for (String key : List.of("menu.allHidden", "settings.section.menu", "settings.shownGames.hint",
                "settings.shownGames.all", "settings.shownGames.none", "settings.shownGames.count")) {
                assertThat(texts.has(key)).as(key + " " + locale).isTrue();
            }
            assertThat(texts.text("settings.shownGames.count", 3L, 40)).contains("3").contains("40");
        }
    }
}
