package net.gazeplay.games.literacy.logic;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class VoiceTest {

    @Test
    void frenchSpeakersHearTheFrenchVoiceAndEveryoneElseTheEnglishOne() {
        assertThat(Voice.forLocale(Locale.FRENCH)).isEqualTo(Voice.FRENCH);
        assertThat(Voice.forLocale(Locale.CANADA_FRENCH)).isEqualTo(Voice.FRENCH);
        assertThat(Voice.forLocale(Locale.of("fra"))).isEqualTo(Voice.FRENCH);
        assertThat(Voice.forLocale(Locale.ENGLISH)).isEqualTo(Voice.ENGLISH);
        assertThat(Voice.forLocale(Locale.GERMAN)).isEqualTo(Voice.ENGLISH);
        assertThat(Voice.forLocale(Locale.of("xx"))).isEqualTo(Voice.ENGLISH);
    }

    @Test
    void pathsFollowTheV1Layout() {
        assertThat(Voice.FRENCH.question("a", true)).isEqualTo("sounds/fra/f/quest/A.mp3");
        assertThat(Voice.FRENCH.letter("z", false)).isEqualTo("sounds/fra/m/letter/Z.mp3");
        assertThat(Voice.ENGLISH.question("i", false)).isEqualTo("sounds/eng/m/quest/I.mp3");
        assertThat(Voice.ENGLISH.letter("i", true)).isEqualTo("sounds/eng/f/letter/I.mp3");
    }

    @Test
    void everyLetterHasItsFourRecordingsPerLanguage() {
        for (Voice voice : Voice.values()) {
            for (String letter : LettersRound.ALPHABET) {
                for (boolean female : new boolean[] {true, false}) {
                    assertResource(voice.question(letter, female));
                    assertResource(voice.letter(letter, female));
                }
            }
        }
    }

    private static void assertResource(String path) {
        assertThat(VoiceTest.class.getResource("/games/literacy/" + path)).as(path).isNotNull();
    }
}
