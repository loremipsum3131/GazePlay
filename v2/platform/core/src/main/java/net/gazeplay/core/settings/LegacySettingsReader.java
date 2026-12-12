package net.gazeplay.core.settings;

import net.gazeplay.core.stats.StatsPolicy;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * Reads the v1 configuration file ({@code ~/GazePlay/GazePlay.properties} or
 * {@code ~/GazePlay/profiles/<name>/GazePlay.properties}) without writing it; changed settings are written by
 * {@link SettingsWriter} (GAZE-COMPAT invariant 7).
 * <p>
 * Keys and defaults are those of v1 {@code Configuration}. Files written before 2022 use
 * {@code EYETRACKER} / {@code FIXATIONLENGTH}, which v1 silently ignores since then; they are read as a
 * fallback, the current keys taking precedence.
 */
public final class LegacySettingsReader {

    private static final Logger log = LoggerFactory.getLogger(LegacySettingsReader.class);

    /** v1 {@code LANGUAGE} codes (ISO 639-2 or GazePlay-specific) to locales. */
    private static final Map<String, String> LANGUAGES = Map.ofEntries(
        Map.entry("alb", "sq"), Map.entry("ara", "ar"), Map.entry("bel", "be"), Map.entry("chn", "zh"),
        Map.entry("deu", "de"), Map.entry("ell", "el"), Map.entry("eng", "en"), Map.entry("fin", "fi"),
        Map.entry("fra", "fr"), Map.entry("hin", "hi"), Map.entry("hrv", "hr"), Map.entry("ind", "id"),
        Map.entry("ita", "it"), Map.entry("jpn", "ja"), Map.entry("nld", "nl"), Map.entry("pol", "pl"),
        Map.entry("por", "pt"), Map.entry("rus", "ru"), Map.entry("spa", "es"), Map.entry("vnm", "vi"),
        Map.entry("zsm", "ms"));

    private LegacySettingsReader() {
    }

    /** v1 configuration file of the default profile, under {@code home}. */
    public static Path defaultProfileFile(Path home) {
        return home.resolve("GazePlay").resolve("GazePlay.properties");
    }

    /**
     * Reads the default profile file {@code ~/GazePlay/GazePlay.properties}; the default files directory is
     * {@code ~/GazePlay/files}, as in v1.
     */
    public static AppSettings read(Path file, Locale systemLocale) {
        return read(file, systemLocale, file.toAbsolutePath().getParent().resolve("files"));
    }

    /**
     * Reads {@code file}; a missing or unreadable file gives the v1 defaults.
     *
     * @param defaultFilesDirectory used when {@code FILE_DIR} is not set: v1 always uses {@code ~/GazePlay/files},
     *                              also for profile files
     */
    public static AppSettings read(Path file, Locale systemLocale, Path defaultFilesDirectory) {
        return fromProperties(load(file), systemLocale, defaultFilesDirectory);
    }

    /** The raw keys of {@code file}; empty when the file is missing or unreadable. */
    public static Properties load(Path file) {
        Properties properties = new Properties();
        if (Files.isRegularFile(file)) {
            // v1 writes the file with Properties.store: ISO-8859-1, other characters as \\u escapes.
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
                properties.load(reader);
            } catch (IOException | IllegalArgumentException e) {
                log.warn("Cannot read {}, using default settings", file, e);
                properties.clear();
            }
        }
        return properties;
    }

    /**
     * The v1 {@code LANGUAGE} code of {@code locale} ({@code fra}, {@code eng}, {@code chn}...), as v1 writes it;
     * the ISO 639-1 code for a language v1 does not know.
     */
    public static String legacyLanguage(Locale locale) {
        String iso = locale.getLanguage();
        return LANGUAGES.entrySet().stream().filter(entry -> entry.getValue().equals(iso)).map(Map.Entry::getKey)
            .findFirst().orElse(iso);
    }

    /** Settings from the raw keys of a v1 file (see {@link #load}). */
    public static AppSettings fromProperties(Properties p, Locale systemLocale, Path defaultFilesDirectory) {
        Settings game = new Settings(
            Duration.ofMillis(positiveInt(first(p, "FIXATION_LENGTH", "FIXATIONLENGTH"), 2000)),
            positiveDouble(p.getProperty("ANIMATION_SPEED_RATIO"), 1),
            ratio(p.getProperty("EFFECTS_VOLUME"), 0.25),
            ratio(p.getProperty("MUSIC_VOLUME"), 0.25),
            bool(p.getProperty("BACKGROUND_ENABLED"), true),
            backgroundStyle(p.getProperty("BACKGROUND_STYLE")),
            positiveInt(p.getProperty("ELEMENT_SIZE"), 100),
            locale(p.getProperty("LANGUAGE"), p.getProperty("COUNTRY"), systemLocale),
            bool(p.getProperty("REWARD_SOUND_ENABLED"), true),
            cssColour(p.getProperty("PROGRESS_BAR_COLOR")),
            positiveInt(p.getProperty("PROGRESS_BAR_SIZE"), 100),
            Duration.ofMillis(nonNegativeLong(p.getProperty("QUESTION_LENGTH"),
                Settings.DEFAULT_QUESTION_LENGTH.toMillis())),
            bool(p.getProperty("QUESTION_REASKED_ON_FAIL"), true),
            userName(p.getProperty("USER_NAME")),
            MascotSettings.read(p));
        String eyeTracker = first(p, "EYE_TRACKER", "EYETRACKER");
        String quitKey = p.getProperty("QUIT_KEY");
        // Pre-2022 files use FILEDIR; the current key is FILE_DIR.
        String filesDirectory = first(p, "FILE_DIR", "FILEDIR");
        return new AppSettings(game,
            (eyeTracker == null || eyeTracker.isBlank()) ? "tobii" : eyeTracker.trim(),
            (quitKey == null || quitKey.isBlank()) ? "Q" : quitKey.trim(),
            path(filesDirectory, defaultFilesDirectory),
            AppSettings.GazeCursor.parse(p.getProperty("GAZE_DRIVEN_CURSOR")),
            new StatsPolicy(StatsPolicy.Recording.parse(p.getProperty(SettingKeys.STATS_RECORDING)),
                StatsPolicy.parseRetentionDays(p.getProperty(SettingKeys.STATS_RETENTION_DAYS))),
            HiddenGames.parse(p.getProperty(SettingKeys.HIDDEN_GAMES)),
            net.gazeplay.core.sing.SingSettings.read(p));
    }

    /** An invalid path (forbidden characters on Windows...) falls back to the default, never stops start-up. */
    static Path path(String value, Path defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Path.of(value.trim());
        } catch (java.nio.file.InvalidPathException e) {
            log.warn("Invalid FILE_DIR {}: using {}", value, defaultValue);
            return defaultValue;
        }
    }

    /** Current key first; a missing or blank current key falls back to the pre-2022 key. */
    private static String first(Properties p, String key, String legacyKey) {
        String value = p.getProperty(key);
        return (value != null && !value.isBlank()) ? value : p.getProperty(legacyKey);
    }

    static Locale locale(String language, String country, Locale systemLocale) {
        if (language == null || language.isBlank()) {
            return systemLocale;
        }
        String code = language.trim().toLowerCase(Locale.ROOT);
        String iso = LANGUAGES.getOrDefault(code, code.length() == 2 ? code : null);
        if (iso == null) {
            log.warn("Unknown LANGUAGE {}, using {}", language, systemLocale);
            return systemLocale;
        }
        return (country == null || country.isBlank()) ? Locale.of(iso) : Locale.of(iso, country.trim());
    }

    private static BackgroundStyle backgroundStyle(String value) {
        if (value != null) {
            for (BackgroundStyle style : BackgroundStyle.values()) {
                if (style.name().equalsIgnoreCase(value.trim())) {
                    return style;
                }
            }
        }
        return BackgroundStyle.DARK;
    }

    private static int positiveInt(String value, int defaultValue) {
        try {
            int parsed = Integer.parseInt(value == null ? "" : value.trim());
            return parsed > 0 ? parsed : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** v1 {@code QUESTION_LENGTH} is a long number of milliseconds; a negative or invalid value gives the default. */
    static long nonNegativeLong(String value, long defaultValue) {
        try {
            long parsed = Long.parseLong(value == null ? "" : value.trim());
            return parsed >= 0 ? parsed : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** The profile's name, without surrounding spaces; empty when not given. */
    static String userName(String value) {
        return value == null ? "" : value.strip();
    }

    private static double positiveDouble(String value, double defaultValue) {
        try {
            double parsed = Double.parseDouble(value == null ? "" : value.trim());
            return parsed > 0 && Double.isFinite(parsed) ? parsed : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** A value between 0 and 1 inclusive (volumes); anything else gives the default. */
    static double ratio(String value, double defaultValue) {
        try {
            double parsed = Double.parseDouble(value == null ? "" : value.trim());
            return parsed >= 0 && parsed <= 1 ? parsed : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** v1 stores a JavaFX CSS colour ("YELLOW", "#ff0000"...); anything else falls back to yellow. */
    static String cssColour(String value) {
        if (value == null || !value.trim().matches("#?[A-Za-z0-9]{1,32}")) {
            return Settings.DEFAULT_PROGRESS_BAR_COLOR;
        }
        try {
            javafx.scene.paint.Color.web(value.trim());
            return value.trim();
        } catch (IllegalArgumentException e) {
            return Settings.DEFAULT_PROGRESS_BAR_COLOR;
        }
    }

    private static boolean bool(String value, boolean defaultValue) {
        return (value == null || value.isBlank()) ? defaultValue : Boolean.parseBoolean(value.trim());
    }
}
