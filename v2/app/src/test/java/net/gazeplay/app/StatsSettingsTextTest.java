package net.gazeplay.app;

import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.stats.StatsPolicy;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Choices and texts of the statistics settings (ADR-0012), in English and French. */
class StatsSettingsTextTest {

    private static BundleTranslations texts(Locale locale) {
        return BundleTranslations.load(StatsSettingsTextTest.class.getClassLoader(), locale,
            BundleTranslations.COMMON_BUNDLE);
    }

    @Test
    void offersTheRetentionsAndKeepsAValueWrittenByHand() {
        assertThat(SettingsScreen.retentionChoices(0)).containsExactly(0, 30, 90, 365);
        assertThat(SettingsScreen.retentionChoices(90)).containsExactly(0, 30, 90, 365);
        assertThat(SettingsScreen.retentionChoices(45)).containsExactly(0, 30, 90, 365, 45);
    }

    @Test
    void retentionsAndPolicyReadInEnglishAndFrench() {
        BundleTranslations english = texts(Locale.ENGLISH);
        BundleTranslations french = texts(Locale.FRENCH);
        assertThat(SettingsScreen.retentionText(english, 0)).isEqualTo("Without limit");
        assertThat(SettingsScreen.retentionText(english, 30)).isEqualTo("30 days");
        assertThat(SettingsScreen.retentionText(french, 365)).isEqualTo("365 jours");
        assertThat(StatisticsScreen.privacyText(english, StatsPolicy.DEFAULT))
            .startsWith("Recording: Full gaze trace. Kept: Without limit.");
        assertThat(StatisticsScreen.privacyText(french, new StatsPolicy(StatsPolicy.Recording.NONE, 90)))
            .startsWith("Enregistrement : Rien. Conservation : 90 jours.");
        for (StatsPolicy.Recording recording : StatsPolicy.Recording.values()) {
            String key = "settings.statsRecording." + recording.name();
            assertThat(english.has(key)).as(key).isTrue();
            assertThat(french.text(key)).isNotEqualTo(english.text(key));
        }
        assertThat(french.text("stats.exportWarning")).contains("non chiffrées");
    }
}
