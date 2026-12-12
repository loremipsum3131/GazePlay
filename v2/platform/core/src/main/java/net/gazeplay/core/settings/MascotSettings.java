package net.gazeplay.core.settings;

import net.gazeplay.sdk.mascot.MascotPreferences;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * The mascot preferences of a profile ({@code MASCOT_*} keys of its {@code GazePlay.properties}, v2 only, ignored
 * and kept by GazePlay 1.x; ADR-0016). A missing or invalid value gives its default: a file edited by hand never
 * stops the start-up.
 */
public final class MascotSettings {

    private MascotSettings() {
    }

    /** The preferences of the raw keys of a profile file. */
    public static MascotPreferences read(Properties p) {
        MascotPreferences defaults = MascotPreferences.DEFAULT;
        String colour = p.getProperty(SettingKeys.MASCOT_COLOR);
        return new MascotPreferences(
            bool(p.getProperty(SettingKeys.MASCOT_ENABLED), defaults.enabled()),
            colour != null && MascotPreferences.isColor(colour.trim()) ? colour.trim() : defaults.color(),
            size(p.getProperty(SettingKeys.MASCOT_SIZE), defaults.sizePercent()),
            bool(p.getProperty(SettingKeys.MASCOT_HALO), defaults.halo()),
            bool(p.getProperty(SettingKeys.MASCOT_HIGH_CONTRAST), defaults.highContrast()),
            bool(p.getProperty(SettingKeys.MASCOT_REDUCED_MOTION), defaults.reducedMotion()),
            bool(p.getProperty(SettingKeys.MASCOT_GREETING), defaults.greeting()),
            name(p.getProperty(SettingKeys.MASCOT_GREETING_NAME)));
    }

    /** The keys to write for {@code preferences}, every one of them (the whole choice of the studio). */
    public static Map<String, String> keys(MascotPreferences preferences) {
        Map<String, String> keys = new LinkedHashMap<>();
        keys.put(SettingKeys.MASCOT_ENABLED, Boolean.toString(preferences.enabled()));
        keys.put(SettingKeys.MASCOT_COLOR, preferences.color());
        keys.put(SettingKeys.MASCOT_SIZE, Integer.toString(preferences.sizePercent()));
        keys.put(SettingKeys.MASCOT_HALO, Boolean.toString(preferences.halo()));
        keys.put(SettingKeys.MASCOT_HIGH_CONTRAST, Boolean.toString(preferences.highContrast()));
        keys.put(SettingKeys.MASCOT_REDUCED_MOTION, Boolean.toString(preferences.reducedMotion()));
        keys.put(SettingKeys.MASCOT_GREETING, Boolean.toString(preferences.greeting()));
        keys.put(SettingKeys.MASCOT_GREETING_NAME, preferences.greetingName());
        return keys;
    }

    /** {@code true} or {@code false} (any case); anything else gives the default. */
    private static boolean bool(String value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        return switch (value.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "true" -> true;
            case "false" -> false;
            default -> defaultValue;
        };
    }

    /** A first name the preferences accept, else empty (never logged: personal data). */
    private static String name(String value) {
        return MascotPreferences.isName(value) ? value.strip() : "";
    }

    /** A whole percentage, clamped to the allowed range; anything else gives the default. */
    private static int size(String value, int defaultValue) {
        try {
            return MascotPreferences.clampSize(Integer.parseInt(value == null ? "" : value.trim()));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
