package net.gazeplay.games.whereisit.logic;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * The {@code questions.csv} file of the caregiver's folder (v1 {@code WhereIsIt} with {@code CUSTOMIZED}, read by v1
 * {@code I18N}): a first line of v1 language codes ({@code ,pictos,fra,eng}), then one line per picture folder, its
 * name first ({@code bus,autobus_1.png,Où est le bus ?}). Read as v1 did: every line split on commas (no
 * quoting), each cell stripped, an empty cell missing; the {@code pictos} column names the pictograms shown under the question, separated
 * by {@code ;}.
 */
public final class CustomQuestions {

    /** The column of the pictograms. */
    public static final String PICTOGRAMS = "pictos";
    /** v1 fallback language. */
    static final String ENGLISH = "eng";
    /** v1 text of a key found in no language. */
    static final String UNTRANSLATED = "[untranslated!] ";

    /** v1 {@code LANGUAGE} codes, by ISO 639-1 language (as the v1 settings and v1 {@code multilinguism.csv}). */
    private static final Map<String, String> LEGACY_LANGUAGES = Map.ofEntries(
        Map.entry("sq", "alb"), Map.entry("ar", "ara"), Map.entry("be", "bel"), Map.entry("zh", "chn"),
        Map.entry("de", "deu"), Map.entry("el", "ell"), Map.entry("en", "eng"), Map.entry("fi", "fin"),
        Map.entry("fr", "fra"), Map.entry("hi", "hin"), Map.entry("hr", "hrv"), Map.entry("id", "ind"),
        Map.entry("it", "ita"), Map.entry("ja", "jpn"), Map.entry("nl", "nld"), Map.entry("pl", "pol"),
        Map.entry("pt", "por"), Map.entry("ru", "rus"), Map.entry("es", "spa"), Map.entry("vi", "vnm"),
        Map.entry("ms", "zsm"));

    /** No file: every question is the v1 "untranslated" text. */
    public static final CustomQuestions NONE = new CustomQuestions(Map.of());

    /** Texts by folder name, then by v1 language code. */
    private final Map<String, Map<String, String>> texts;

    private CustomQuestions(Map<String, Map<String, String>> texts) {
        this.texts = texts;
    }

    /** Reads the text of {@code questions.csv}. */
    public static CustomQuestions parse(String csv) {
        Objects.requireNonNull(csv, "csv");
        List<String> lines = csv.lines().toList();
        if (lines.isEmpty()) {
            return NONE;
        }
        String[] languages = lines.get(0).split(",", -1);
        Map<String, Map<String, String>> texts = new HashMap<>();
        for (String line : lines.subList(1, lines.size())) {
            String[] cells = line.split(",", -1);
            String key = cells[0].strip();
            // v1 failed on a line longer than the header; its extra cells are ignored here.
            for (int column = 1; column < cells.length && column < languages.length; column++) {
                texts.computeIfAbsent(key, k -> new HashMap<>()).put(languages[column].strip(), cells[column].strip());
            }
        }
        return new CustomQuestions(texts);
    }

    /**
     * v1 {@code Multilinguism.getTranslation}: the text of {@code key} in {@code language}; when it is missing or
     * blank, the English one; when that is missing or empty too, {@code [untranslated!] <key>}.
     */
    public String text(String key, String language) {
        String text = raw(key, language);
        if (text == null || text.isBlank()) {
            String english = raw(key, ENGLISH);
            return english == null || english.isEmpty() ? UNTRANSLATED + key : english;
        }
        return text;
    }

    /**
     * v1 {@code getPictograms}: the file names of the {@code pictos} column of {@code folder}, separated by
     * {@code ;}, no-break spaces read as spaces, stripped (the v1 fallback to the English question applies, as in v1,
     * whose files then do not exist).
     */
    public List<String> pictograms(String folder) {
        return java.util.Arrays.stream(text(folder, PICTOGRAMS).split(";", -1))
            .map(token -> token.replace(' ', ' ').strip())
            .filter(token -> !token.isEmpty())
            .toList();
    }

    private String raw(String key, String language) {
        Map<String, String> byLanguage = texts.get(key);
        return byLanguage == null ? null : byLanguage.get(language);
    }

    /** The v1 {@code LANGUAGE} code of {@code locale} ({@code fra}, {@code eng}, {@code chn}...). */
    public static String legacyLanguage(Locale locale) {
        String iso = locale.getLanguage();
        return LEGACY_LANGUAGES.getOrDefault(iso, iso);
    }
}
