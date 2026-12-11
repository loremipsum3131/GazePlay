package net.gazeplay.games.flowerofnumbers;

import net.gazeplay.games.flowerofnumbers.logic.Flower;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class NumberWordsTest {

    @Test
    void measuresTheWordsOfEveryLanguageOfTheGame() throws IOException {
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/games/flowerofnumbers/i18n"))) {
            assertThat(files.map(file -> file.getFileName().toString())
                .filter(name -> name.startsWith("messages_"))
                .map(name -> name.substring("messages_".length(), name.length() - ".properties".length())))
                .containsExactlyInAnyOrderElementsOf(NumberWords.LANGUAGES);
        }

        // English and the 20 other languages of the v1 numbers.csv, all complete.
        assertThat(NumberWords.allLanguages()).hasSize(21 * Flower.NUMBER_LIMIT)
            .contains("twenty", "vingt", "yhdeksäntoista", "二十");
    }
}
