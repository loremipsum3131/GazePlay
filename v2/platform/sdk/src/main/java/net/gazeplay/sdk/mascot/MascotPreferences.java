package net.gazeplay.sdk.mascot;

import javafx.scene.paint.Color;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The mascot preferences of a profile (v2-only keys of its {@code GazePlay.properties}, ignored and kept by v1;
 * ADR-0016). Games read them with {@code ctx.settings().mascot()}.
 *
 * @param enabled       {@code MASCOT_ENABLED}, default true: a game showing the mascot leaves it out when false
 * @param color         {@code MASCOT_COLOR}, body colour {@code #RRGGBB}, default {@code #FFB800} (Mango)
 * @param sizePercent   {@code MASCOT_SIZE}, percentage of the size a game chooses, {@value #MIN_SIZE} to
 *                      {@value #MAX_SIZE}, default 100
 * @param halo          {@code MASCOT_HALO}, default false: static halo separating the mascot from the backdrop
 * @param highContrast  {@code MASCOT_HIGH_CONTRAST}, default false: thicker outline
 * @param reducedMotion {@code MASCOT_REDUCED_MOTION}, default false: no movement, static poses
 */
public record MascotPreferences(boolean enabled, String color, int sizePercent, boolean halo, boolean highContrast,
                                boolean reducedMotion) {

    public static final int MIN_SIZE = 50;
    public static final int MAX_SIZE = 200;
    /** Step of the size controls. */
    public static final int SIZE_STEP = 25;
    private static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{6}");

    /** Defaults: shown, Mango, 100 %, no halo, normal outline, normal motion. */
    public static final MascotPreferences DEFAULT = new MascotPreferences(true, MascotPreset.MANGO.hex(), 100, false,
        false, false);

    public MascotPreferences {
        Objects.requireNonNull(color, "color");
        if (!isColor(color)) {
            throw new IllegalArgumentException("color must be #RRGGBB: " + color);
        }
        color = color.toUpperCase(java.util.Locale.ROOT);
        if (sizePercent < MIN_SIZE || sizePercent > MAX_SIZE) {
            throw new IllegalArgumentException("sizePercent must be within " + MIN_SIZE + ".." + MAX_SIZE + ": "
                + sizePercent);
        }
    }

    /** Whether {@code value} is a colour these preferences accept ({@code #RRGGBB}). */
    public static boolean isColor(String value) {
        return value != null && HEX.matcher(value).matches();
    }

    /** {@code value} within {@value #MIN_SIZE}..{@value #MAX_SIZE}. */
    public static int clampSize(int value) {
        return Math.clamp(value, MIN_SIZE, MAX_SIZE);
    }

    public Color bodyColor() {
        return Color.web(color);
    }

    /** The kit palette with the chosen body colour. */
    public MascotPalette palette() {
        return MascotPalette.DEFAULT.withBody(bodyColor());
    }

    public MascotPreferences withEnabled(boolean value) {
        return new MascotPreferences(value, color, sizePercent, halo, highContrast, reducedMotion);
    }

    public MascotPreferences withColor(Color value) {
        return new MascotPreferences(enabled, MascotPalette.hex(value), sizePercent, halo, highContrast,
            reducedMotion);
    }

    public MascotPreferences withSizePercent(int value) {
        return new MascotPreferences(enabled, color, clampSize(value), halo, highContrast, reducedMotion);
    }

    public MascotPreferences withHalo(boolean value) {
        return new MascotPreferences(enabled, color, sizePercent, value, highContrast, reducedMotion);
    }

    public MascotPreferences withHighContrast(boolean value) {
        return new MascotPreferences(enabled, color, sizePercent, halo, value, reducedMotion);
    }

    public MascotPreferences withReducedMotion(boolean value) {
        return new MascotPreferences(enabled, color, sizePercent, halo, highContrast, value);
    }
}
