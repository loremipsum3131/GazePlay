package net.gazeplay.sdk.mascot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** The babble of BlooBloop: syllables of French and English text, melody of a sentence. */
class MascotSpeechTest {

    @ParameterizedTest
    @CsvSource({
        "Alex, 3", "Bonjour, 2", "Hello, 2", "Louise, 2", "Léa, 2", "Chloé, 2", "Paul, 1", "Mr, 1", "!, 0",
        "'Bonjour Alex !', 5", "'Hello Alex!', 5", "'Bonjour !', 2", "Emma, 2", "Théo, 2"})
    void syllablesAreCounted(String text, int expected) {
        assertThat(MascotSpeech.syllables(text)).as(text).isEqualTo(expected);
    }

    @Test
    void aSentenceRisesThenFallsByGentleStepsOfAPentatonicScale() {
        for (int count = 1; count <= 14; count++) {
            int[] keys = MascotSpeech.melody(count);
            assertThat(keys).hasSize(count);
            int peak = 0;
            for (int i = 1; i < count; i++) {
                if (keys[i] > keys[peak]) {
                    peak = i;
                }
            }
            for (int i = 1; i < count; i++) {
                int pentatonicStep = Math.abs(index(keys[i]) - index(keys[i - 1]));
                assertThat(pentatonicStep).as("one step at a time, %d syllables", count).isLessThanOrEqualTo(1);
                assertThat(keys[i] - keys[i - 1]).as("never more than a minor third").isBetween(-3, 3);
                if (i <= peak) {
                    assertThat(keys[i]).as("rising up to the peak").isGreaterThanOrEqualTo(keys[i - 1]);
                } else {
                    assertThat(keys[i]).as("then falling").isLessThanOrEqualTo(keys[i - 1]);
                }
            }
            if (count >= 3) {
                assertThat(peak).as("the peak inside the sentence").isBetween(1, count - 2);
            }
            assertThat(Arrays.stream(keys).allMatch(key -> index(key) >= 0)).as("pentatonic, high").isTrue();
        }
        assertThat(MascotSpeech.melody(5)).containsExactly(74, 76, 79, 76, 74);
        assertThat(MascotSpeech.melody(0)).isEmpty();
    }

    @Test
    void aboutSevenSyllablesPerSecondOnASoftHighInstrument() {
        assertThat(1000.0 / MascotSpeech.SYLLABLE_MILLIS).isBetween(6.0, 8.0);
        assertThat(MascotSpeech.PROGRAM).as("General MIDI music box").isEqualTo(10);
        assertThat(MascotSpeech.READING_MILLIS).isBetween(1500, 2000);
    }

    private static int index(int key) {
        for (int i = 0; i < MascotSpeech.SCALE.length; i++) {
            if (MascotSpeech.SCALE[i] == key) {
                return i;
            }
        }
        return -1;
    }
}
