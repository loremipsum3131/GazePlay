package net.gazeplay.games.literacy.logic;

import java.util.Locale;
import java.util.MissingResourceException;

/**
 * Recorded voices of Letters (v1 {@code data/literacy/sounds/<language>/<f|m>/<quest|letter>/<LETTER>.mp3}): French
 * when the user's language is French, English for every other language (v1 {@code Letters} constructor); a female or
 * a male voice drawn at random for each sound.
 */
public enum Voice {
    FRENCH("fra"),
    ENGLISH("eng");

    private final String folder;

    Voice(String folder) {
        this.folder = folder;
    }

    /** v1: {@code "fra"} for French, {@code "eng"} otherwise. */
    public static Voice forLocale(Locale locale) {
        String language;
        try {
            language = locale.getISO3Language();
        } catch (MissingResourceException e) {
            language = locale.getLanguage();
        }
        return "fra".equalsIgnoreCase(language) ? FRENCH : ENGLISH;
    }

    /** "Choose the letter …" asked at the start of a round. */
    public String question(String letter, boolean female) {
        return path("quest", letter, female);
    }

    /** The letter alone, said when a cell showing it is selected. */
    public String letter(String letter, boolean female) {
        return path("letter", letter, female);
    }

    private String path(String kind, String letter, boolean female) {
        return "sounds/" + folder + "/" + (female ? "f" : "m") + "/" + kind + "/" + letter.toUpperCase(Locale.ROOT)
            + ".mp3";
    }
}
