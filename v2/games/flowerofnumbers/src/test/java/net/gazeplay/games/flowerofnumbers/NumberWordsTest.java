package net.gazeplay.games.flowerofnumbers;

import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.games.flowerofnumbers.logic.Flower;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class NumberWordsTest {

    @Test
    void measuresTheWordsOfEveryLanguageOfTheGame() throws IOException {
        // The game has a file for every language of GazePlay.
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/games/flowerofnumbers/i18n"))) {
            assertThat(files.map(file -> file.getFileName().toString())
                .filter(name -> name.startsWith("messages_"))
                .map(name -> name.substring("messages_".length(), name.length() - ".properties".length())))
                .containsExactlyInAnyOrderElementsOf(BundleTranslations.LANGUAGES.subList(1,
                    BundleTranslations.LANGUAGES.size()));
        }

        // English and the 20 other languages of the v1 numbers.csv, all complete.
        BundleTranslations translations = BundleTranslations.forGame(getClass().getClassLoader(), Locale.ENGLISH,
            List.of("games/flowerofnumbers/"));
        assertThat(NumberWords.allLanguages(translations)).hasSize(21 * Flower.NUMBER_LIMIT)
            .contains("twenty", "vingt", "yhdeksäntoista", "二十");
    }
}
