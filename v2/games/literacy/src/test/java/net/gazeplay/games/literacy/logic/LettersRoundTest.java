package net.gazeplay.games.literacy.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LettersRoundTest {

    @Test
    void lettersAreTheTwentySixLatinLetters() {
        assertThat(LettersRound.ALPHABET).hasSize(26).doesNotHaveDuplicates()
            .allSatisfy(letter -> assertThat(letter).matches("[a-z]"));
        RandomGenerator random = new SplittableRandom(1);
        for (int i = 0; i < 500; i++) {
            assertThat(LettersRound.ALPHABET).contains(LettersRound.pickLetter(random));
        }
    }

    @ParameterizedTest
    @CsvSource({"2, 2", "2, 3", "3, 3"})
    void theAskedLetterIsAlwaysShownAndCountsAsRemaining(int lines, int columns) {
        for (long seed = 0; seed < 300; seed++) {
            LettersRound round = LettersRound.generate(lines, columns, "k", new SplittableRandom(seed));

            assertThat(round.lines()).isEqualTo(lines);
            assertThat(round.columns()).isEqualTo(columns);
            int shown = 0;
            for (int i = 0; i < lines; i++) {
                for (int j = 0; j < columns; j++) {
                    assertThat(LettersRound.ALPHABET).contains(round.letterAt(i, j));
                    if (round.isMain(i, j)) {
                        shown++;
                    }
                }
            }
            assertThat(shown).isPositive().isEqualTo(round.remaining());
            assertThat(round.won()).isFalse();
        }
    }

    @Test
    void theAskedLetterFillsAboutSixtyPercentOfTheGrid() {
        // v1: 1 sure cell; each other cell: below 0.6 - 1/9 the asked letter, else 1 chance in 26.
        int cells = 0;
        int asked = 0;
        for (long seed = 0; seed < 2000; seed++) {
            LettersRound round = LettersRound.generate(3, 3, "a", new SplittableRandom(seed));
            cells += 9;
            asked += round.remaining();
        }
        double expected = (1 + 8 * (0.6 - 1d / 9 + (0.4 + 1d / 9) / 26)) / 9;
        assertThat((double) asked / cells).isBetween(expected - 0.02, expected + 0.02);
    }

    @Test
    void theSameSeedGivesTheSameGrid() {
        LettersRound first = LettersRound.generate(3, 3, "m", new SplittableRandom(7));
        LettersRound second = LettersRound.generate(3, 3, "m", new SplittableRandom(7));
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                assertThat(second.letterAt(i, j)).isEqualTo(first.letterAt(i, j));
            }
        }
    }

    @Test
    void anotherLetterChangesNothing() {
        LettersRound round = LettersRound.of("b", new String[][] {{"b", "x"}, {"b", "y"}});

        assertThat(round.select(0, 1)).isEqualTo(LettersRound.Outcome.WRONG);
        assertThat(round.select(0, 1)).isEqualTo(LettersRound.Outcome.WRONG);
        assertThat(round.remaining()).isEqualTo(2);
        assertThat(round.isRemoved(0, 1)).isFalse();
    }

    @Test
    void eachAskedLetterIsRemovedOnceAndTheLastOneWinsAndClearsEverything() {
        LettersRound round = LettersRound.of("b", new String[][] {{"b", "x"}, {"b", "y"}});

        assertThat(round.select(0, 0)).isEqualTo(LettersRound.Outcome.CORRECT);
        assertThat(round.isRemoved(0, 0)).isTrue();
        assertThat(round.remaining()).isEqualTo(1);
        assertThat(round.select(0, 0)).isEqualTo(LettersRound.Outcome.IGNORED);
        assertThat(round.remaining()).isEqualTo(1);

        assertThat(round.select(1, 0)).isEqualTo(LettersRound.Outcome.WON);
        assertThat(round.won()).isTrue();
        assertThat(round.isRemoved(0, 1)).isTrue();
        assertThat(round.isRemoved(1, 1)).isTrue();
        assertThat(round.select(0, 1)).isEqualTo(LettersRound.Outcome.IGNORED);
    }

    @Test
    void aSingleAskedLetterWinsAtOnce() {
        LettersRound round = LettersRound.of("q", new String[][] {{"q", "x"}});

        assertThat(round.select(0, 0)).isEqualTo(LettersRound.Outcome.WON);
    }

    @Test
    void anEmptyGridIsRejected() {
        assertThatThrownBy(() -> LettersRound.generate(0, 3, "a", new SplittableRandom(1)))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
