package net.gazeplay.core.i18n;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Map;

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
    void aGameOfAModuleFindsItsOwnTextsThenTheModuleTexts() {
        BundleTranslations fr = BundleTranslations.forGame(loader, Locale.FRENCH,
            List.of("games/test-game-extra/", "games/test-game/"));

        assertThat(fr.text("game.name")).isEqualTo("Jeu en plus");
        // A text the game has in English only stays the game's own (never the module's game description).
        assertThat(fr.text("game.description")).isEqualTo("The extra game");
        assertThat(fr.text("module.text")).isEqualTo("Texte du module");
        assertThat(fr.text("variant.title")).isEqualTo("Choisis une variante");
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
    void readsAKeyInEveryLanguageThatDefinesIt() {
        BundleTranslations jp = BundleTranslations.forGame(loader, Locale.JAPANESE,
            List.of("games/test-game-extra/", "games/test-game/"));

        // English first; the game's own file first, then the module's; no English text for French.
        assertThat(jp.inAllLanguages("game.name")).containsExactly(
            Map.entry(Locale.ENGLISH, "Extra game"), Map.entry(Locale.FRENCH, "Jeu en plus"));
        assertThat(jp.inAllLanguages("module.text")).containsEntry(Locale.FRENCH, "Texte du module");
        assertThat(jp.inAllLanguages("no.such.key")).isEmpty();
        assertThat(BundleTranslations.LANGUAGES).hasSize(21).startsWith("en");
    }

    @Test
    void missingKeyIsVisibleButDoesNotFail() {
        BundleTranslations en = BundleTranslations.load(loader, Locale.ENGLISH, BundleTranslations.COMMON_BUNDLE);

        assertThat(en.text("no.such.key")).isEqualTo("!no.such.key!");
        assertThat(en.has("menu.title")).isTrue();
    }
}
