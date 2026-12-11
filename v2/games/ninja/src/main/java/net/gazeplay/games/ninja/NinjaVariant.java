package net.gazeplay.games.ninja;

import net.gazeplay.sdk.GroupedVariant;

/**
 * Trajectory of the target (v1 {@code NinjaGameVariant}, same names and order). Labels: {@code variant.<NAME>}.
 * The {@code DYNAMIC_} variants adapt the speed to the player (v1 labels containing "Dynamic").
 */
public enum NinjaVariant implements GroupedVariant {
    RANDOM,
    VERTICAL,
    HORIZONTAL,
    DIAGONAL_UPPER_LEFT_TO_LOWER_RIGHT,
    DIAGONAL_UPPER_RIGHT_TO_LOWER_LEFT,

    DYNAMIC_RANDOM,
    DYNAMIC_VERTICAL,
    DYNAMIC_HORIZONTAL,
    DYNAMIC_DIAGONAL_UPPER_LEFT_TO_LOWER_RIGHT,
    DYNAMIC_DIAGONAL_UPPER_RIGHT_TO_LOWER_LEFT;

    /** Whether the speed adapts to the player (v1: label contains "Dynamic"). */
    public boolean isDynamic() {
        return name().startsWith("DYNAMIC_");
    }

    /** Whether the target jumps between random positions (otherwise it goes back and forth on a line). */
    public boolean isRandom() {
        return this == RANDOM || this == DYNAMIC_RANDOM;
    }

    /** v1 tabs of the variant dialog: Static, Dynamic. */
    @Override
    public String group() {
        return isDynamic() ? "DYNAMIC" : "STATIC";
    }
}
