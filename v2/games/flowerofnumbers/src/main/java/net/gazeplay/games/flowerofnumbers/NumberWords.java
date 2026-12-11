package net.gazeplay.games.flowerofnumbers;

import net.gazeplay.games.flowerofnumbers.logic.Flower;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * The number words of every language of the game. v1 drew the words in a box as wide as the widest word of
 * all its languages ({@code calculateMaxWordSize}), so that they have the same size whatever the language; the
 * words shown come from {@code context.translations()}, this class only measures. The languages are those of
 * the v1 {@code numbers.csv}, extracted to {@code i18n/messages_<language>.properties} (English in the base
 * file).
 */
final class NumberWords {

    static final String BUNDLE = "games.flowerofnumbers.i18n.messages";

    /** Languages of {@code numbers.csv} other than English (the base bundle). */
    static final List<String> LANGUAGES = List.of("ar", "be", "de", "el", "es", "fi", "fr", "hi", "hr", "id", "it",
        "ja", "ms", "nl", "pl", "pt", "ru", "sq", "vi", "zh");

    private static final ResourceBundle.Control NO_FALLBACK =
        ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private NumberWords() {
    }

    /** Translation key of the word of {@code value}. */
    static String key(int value) {
        return "number." + value;
    }

    /** The words of 1 to {@link Flower#NUMBER_LIMIT} in English and in every other language of the game. */
    static List<String> allLanguages() {
        List<String> words = new ArrayList<>();
        ClassLoader loader = NumberWords.class.getClassLoader();
        List<Locale> locales = new ArrayList<>();
        locales.add(Locale.ROOT);
        LANGUAGES.forEach(language -> locales.add(Locale.of(language)));
        for (Locale locale : locales) {
            ResourceBundle bundle = ResourceBundle.getBundle(BUNDLE, locale, loader, NO_FALLBACK);
            for (int value = 1; value <= Flower.NUMBER_LIMIT; value++) {
                if (bundle.containsKey(key(value))) {
                    words.add(bundle.getString(key(value)));
                }
            }
        }
        return words;
    }
}
