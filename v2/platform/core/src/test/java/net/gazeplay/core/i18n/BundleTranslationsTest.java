package net.gazeplay.core.i18n;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class BundleTranslationsTest {

    private final ClassLoader loader = getClass().getClassLoader();

    @Test
    void gameTextsComeFirstThenCommonTexts() {
        BundleTranslations fr = BundleTranslations.load(loader, Locale.FRENCH,
            BundleTranslations.gameBundle("games/test-game/"), BundleTranslations.COMMON_BUNDLE);

        assertThat(fr.text("game.name")).isEqualTo("Jeu de test");
        assertThat(fr.text("variant.title")).isEqualTo("Choisis une variante");
        assertThat(fr.text("menu.quitHint", "Q")).isEqualTo("Appuie sur Q pour quitter un jeu");
    }

    @Test
    void missingLanguageFallsBackToEnglishNotToTheSystemLanguage() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.FRENCH);
            BundleTranslations jp = BundleTranslations.load(loader, Locale.JAPANESE,
                BundleTranslations.gameBundle("games/test-game/"));

            assertThat(jp.text("game.name")).isEqualTo("Test game");
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void missingKeyIsVisibleButDoesNotFail() {
        BundleTranslations en = BundleTranslations.load(loader, Locale.ENGLISH, BundleTranslations.COMMON_BUNDLE);

        assertThat(en.text("no.such.key")).isEqualTo("!no.such.key!");
        assertThat(en.has("menu.title")).isTrue();
    }
}
