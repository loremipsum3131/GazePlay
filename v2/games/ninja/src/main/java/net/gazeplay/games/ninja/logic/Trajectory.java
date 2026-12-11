package net.gazeplay.games.ninja.logic;

import net.gazeplay.games.ninja.NinjaVariant;

import java.util.random.RandomGenerator;

/**
 * Where and how fast the target moves, with the exact v1 formulas ({@code ninja.Target.move}). Positions are the
 * top-left corner of the target's square. Pure logic, unit-tested.
 *
 * @param first  first end of a back-and-forth line: the target starts at {@code second} and goes there first
 * @param second second end of a back-and-forth line, where the target is placed when the line starts
 */
public record Trajectory(Position first, Position second) {

    /** v1: the base length of a non-adaptive move is drawn between 1 and 3 s. */
    public static int randomLength(RandomGenerator random) {
        return random.nextInt(2000) + 1000;
    }

    /**
     * Duration of the next move before the animation speed ratio: v1 uses the random length for {@code RANDOM},
     * twice that length for the other fixed-speed lines, and the adaptive length for the {@code DYNAMIC_} variants.
     */
    public static long baseDuration(NinjaVariant variant, int randomLength, long adaptiveLength) {
        if (variant.isDynamic()) {
            return adaptiveLength;
        }
        return variant == NinjaVariant.RANDOM ? randomLength : randomLength * 2L;
    }

    /**
     * Duration of a {@code DYNAMIC_RANDOM} jump of {@code distance} pixels (v1: proportional to the distance, by
     * the whole number of adaptive milliseconds per pixel of screen height; 1 ms per pixel below one).
     */
    public static long dynamicRandomDuration(long length, double height, double distance) {
        int ratio = (int) (length / height);
        int proportional = (int) (distance * ratio);
        return ratio != 0 ? proportional : (int) distance;
    }

    /**
     * The back-and-forth line of a non-random variant, for a target whose top-left corner is at
     * ({@code layoutX}, {@code layoutY}) in an area of {@code width} x {@code height}.
     *
     * @throws IllegalArgumentException for {@code RANDOM} and {@code DYNAMIC_RANDOM}
     */
    public static Trajectory backAndForth(NinjaVariant variant, double layoutX, double layoutY, double width,
                                          double height, int elementSize) {
        return switch (variant) {
            case VERTICAL, DYNAMIC_VERTICAL ->
                new Trajectory(new Position(layoutX, elementSize), new Position(layoutX, height - elementSize));
            // v1 bug fixed for DYNAMIC_HORIZONTAL: v1 used the target's horizontal position as the height of the
            // line, which put the target below the screen (unreachable for the rest of the game) whenever that
            // position exceeded the screen height.
            case HORIZONTAL, DYNAMIC_HORIZONTAL ->
                new Trajectory(new Position(elementSize, layoutY), new Position(width - elementSize, layoutY));
            case DIAGONAL_UPPER_LEFT_TO_LOWER_RIGHT, DYNAMIC_DIAGONAL_UPPER_LEFT_TO_LOWER_RIGHT ->
                new Trajectory(new Position(elementSize, elementSize),
                    new Position(width - elementSize, height - elementSize));
            // v1: this diagonal ends on the left edge (0), not one element size away from it.
            case DIAGONAL_UPPER_RIGHT_TO_LOWER_LEFT, DYNAMIC_DIAGONAL_UPPER_RIGHT_TO_LOWER_LEFT ->
                new Trajectory(new Position(width - elementSize, elementSize), new Position(0, height - elementSize));
            case RANDOM, DYNAMIC_RANDOM -> throw new IllegalArgumentException("No line for " + variant);
        };
    }
}
