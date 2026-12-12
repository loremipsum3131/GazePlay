package net.gazeplay.sdk.mascot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * How BlooBloop "speaks": no words, a babble of soft high notes, one per syllable of the text it shows in its speech
 * bubble ({@link MascotView#say}). Pure logic: syllables of French or English text (simple rules, not a dictionary),
 * and the melody of a sentence (rising then falling, one step of a major pentatonic scale at a time).
 */
public final class MascotSpeech {

    /** General MIDI program of the babble: Music Box (soft, high). */
    public static final int PROGRAM = 10;
    /** One syllable every 140 ms: about 7 syllables per second. */
    public static final int SYLLABLE_MILLIS = 140;
    /** The bubble stays this long after the last syllable, to be read. */
    public static final int READING_MILLIS = 1800;
    /** Major pentatonic scale from C5 (72): C D E G A, then the next octave. */
    static final int[] SCALE = {72, 74, 76, 79, 81, 84, 86, 88};
    /** First degree of a sentence, and the highest it may reach. */
    private static final int START_DEGREE = 1;
    private static final int MAX_DEGREE = 6;

    private static final java.util.regex.Pattern WORDS = java.util.regex.Pattern.compile("[^\\p{L}]+");
    private static final String VOWELS = "aeiouyàâäéèêëîïôöùûüÿœæ";
    /** Vowel groups sounded as one syllable (French and English), longest first. */
    private static final List<String> GROUPS = List.of("eau", "œu", "oeu", "ou", "au", "ai", "ei", "oi", "eu", "ui",
        "ie", "ay", "ey", "oy", "ee", "oo", "ea", "œ");

    private MascotSpeech() {
    }

    /** Number of syllables of {@code text}: at least one per word that has letters. */
    public static int syllables(String text) {
        int count = 0;
        for (String word : WORDS.split(text.toLowerCase(Locale.ROOT), -1)) {
            if (!word.isEmpty()) {
                count += wordSyllables(word);
            }
        }
        return count;
    }

    /**
     * Syllables of one word: its vowel nuclei, a known group ({@code ou}, {@code eau}, {@code ai}...) counting as
     * one; a final silent {@code e} or {@code es} after a consonant (French: "Louise") is not counted.
     */
    static int wordSyllables(String word) {
        int nuclei = 0;
        int i = 0;
        while (i < word.length()) {
            if (VOWELS.indexOf(word.charAt(i)) < 0) {
                i++;
                continue;
            }
            int length = 1;
            for (String group : GROUPS) {
                if (word.startsWith(group, i)) {
                    length = group.length();
                    break;
                }
            }
            nuclei++;
            i += length;
        }
        boolean silentE = nuclei > 1 && (word.endsWith("e") || word.endsWith("es"))
            && endsAfterConsonant(word);
        return Math.max(1, silentE ? nuclei - 1 : nuclei);
    }

    private static boolean endsAfterConsonant(String word) {
        int e = word.endsWith("es") ? word.length() - 2 : word.length() - 1;
        return e > 0 && VOWELS.indexOf(word.charAt(e - 1)) < 0;
    }

    /**
     * MIDI keys of a sentence of {@code count} syllables: one pentatonic step at a time, rising up to about 60 % of
     * the sentence, then falling back, never below the start of the scale.
     */
    public static int[] melody(int count) {
        int[] keys = new int[Math.max(0, count)];
        int peak = Math.max(0, (int) Math.ceil(count * 0.6) - 1);
        int degree = START_DEGREE;
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) {
                degree += i <= peak ? 1 : -1;
            }
            degree = Math.clamp(degree, 0, MAX_DEGREE);
            keys[i] = SCALE[degree];
        }
        return keys;
    }

    /** The syllables' keys of {@code text}. */
    static List<Integer> notes(String text) {
        List<Integer> notes = new ArrayList<>();
        for (int key : melody(syllables(text))) {
            notes.add(key);
        }
        return notes;
    }
}
