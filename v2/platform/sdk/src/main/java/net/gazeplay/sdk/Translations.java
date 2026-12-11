package net.gazeplay.sdk;

/**
 * Texts in the user's language, from {@code games/<id>/i18n/messages_<lang>.properties} (UTF-8), falling
 * back to English, then to the application's common texts.
 */
public interface Translations {

    /** Text for {@code key}, formatted with {@link java.text.MessageFormat} when arguments are given. */
    String text(String key, Object... arguments);
}
