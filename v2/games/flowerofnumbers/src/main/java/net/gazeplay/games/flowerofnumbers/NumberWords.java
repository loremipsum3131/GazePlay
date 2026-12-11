package net.gazeplay.games.flowerofnumbers;

import net.gazeplay.games.flowerofnumbers.logic.Flower;
import net.gazeplay.sdk.Translations;

import java.util.ArrayList;
import java.util.List;

/**
 * The number words of every language of the game. v1 drew the words in a box as wide as the widest word of
 * all its languages ({@code calculateMaxWordSize}), so that they have the same size whatever the language; the
 * words shown come from {@code context.translations().text}, this class only measures. The languages are those of
 * the v1 {@code numbers.csv}, extracted to {@code i18n/messages_<language>.properties} (English in the base
 * file).
 */
final class NumberWords {

    private NumberWords() {
    }

    /** Translation key of the word of {@code value}. */
    static String key(int value) {
        return "number." + value;
    }

    /** The words of 1 to {@link Flower#NUMBER_LIMIT} in every language of the game ({@code inAllLanguages}). */
    static List<String> allLanguages(Translations translations) {
        List<String> words = new ArrayList<>();
        for (int value = 1; value <= Flower.NUMBER_LIMIT; value++) {
            words.addAll(translations.inAllLanguages(key(value)).values());
        }
        return words;
    }
}
