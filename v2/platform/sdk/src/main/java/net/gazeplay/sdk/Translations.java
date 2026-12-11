package net.gazeplay.sdk;

import java.util.Locale;
import java.util.Map;

/**
 * Texts in the user's language, from {@code games/<id>/i18n/messages_<lang>.properties} (UTF-8), falling
 * back to English, then to the application's common texts.
 */
public interface Translations {

    /** Text for {@code key}, formatted with {@link java.text.MessageFormat} when arguments are given. */
    String text(String key, Object... arguments);

    /**
     * The text of {@code key} in every language of GazePlay that defines it, without formatting: English (the base
     * texts, {@link Locale#ENGLISH}) first, then the other languages; a language without this key is left out, never
     * replaced by English. For a game that lays out its texts once for all languages (v1 flowerOfNumbers sizes its
     * words to the longest of every language).
     *
     * @return an ordered, unmodifiable map from language ({@code Locale.of("fr")}) to text; empty if no language
     *         defines {@code key}
     */
    Map<Locale, String> inAllLanguages(String key);
}
