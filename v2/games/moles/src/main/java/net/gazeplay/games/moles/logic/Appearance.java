package net.gazeplay.games.moles.logic;

/** Display rules of v1 {@code Moles} that depend on the settings. */
public final class Appearance {

    private Appearance() {
    }

    /**
     * Brightness of the ground pictures (v1 {@code Moles.adjustBackground}): 0.5 (light style) or 0 (dark) with
     * the background enabled; 1 (white, light) or -1 (black, dark) without.
     */
    public static double groundBrightness(boolean backgroundEnabled, boolean lightStyle) {
        int coefficient = lightStyle ? 2 : 0;
        return backgroundEnabled ? coefficient * 0.25 : coefficient - 1;
    }

    /** Text of the score label: v1 {@code "Score:<n>"}, with the word translated ({@code label}). */
    public static String scoreText(String label, int whacked) {
        return label + ":" + whacked;
    }
}
