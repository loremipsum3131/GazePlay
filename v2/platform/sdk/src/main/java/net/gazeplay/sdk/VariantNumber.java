package net.gazeplay.sdk;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A whole number chosen on the variant screen with the variant (v1 trainSwitches: number of trains, typed in a text
 * field of {@code GameVariantDialog}). The screen shows it between a "−" and a "+" tile, selectable by gaze (held:
 * one step per fixation) or click, bounded by {@code min} and {@code max}; the game reads it with
 * {@link GameContext#variantNumber()}.
 *
 * @param key          label of the number: text {@code number.<key>} of the game ({@link #KEY_PATTERN})
 * @param min          smallest value
 * @param max          largest value, at least {@code min}
 * @param defaultValue value when the screen opens (v1 trainSwitches: 10), between {@code min} and {@code max}
 */
public record VariantNumber(String key, int min, int max, int defaultValue) {

    /** Allowed keys: letters, digits and underscores. */
    public static final Pattern KEY_PATTERN = Pattern.compile("[A-Za-z0-9_]{1,64}");

    public VariantNumber {
        Objects.requireNonNull(key, "key");
        if (!KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid number key: " + key);
        }
        if (max < min) {
            throw new IllegalArgumentException("max " + max + " < min " + min);
        }
        if (defaultValue < min || defaultValue > max) {
            throw new IllegalArgumentException("default " + defaultValue + " outside " + min + ".." + max);
        }
    }

    /** {@code value} brought back between {@link #min()} and {@link #max()}. */
    public int clamp(int value) {
        return Math.clamp(value, min, max);
    }
}
