package net.gazeplay.games.shooter.logic;

import java.util.random.RandomGenerator;

/**
 * v1 {@code moveBox}: every 8 s the cage either bobs (vertical move out and back), slides to the other side, or
 * both. One draw of {@code nextInt(3)}: 0 bob, 1 slide, 2 both.
 *
 * @param bobs   whether the cage moves vertically (2 s out, 0.5 s back)
 * @param slides whether the cage slides horizontally (3 s); the side changes only then
 */
public record CageMove(boolean bobs, boolean slides) {

    /** First vertical move, in milliseconds. */
    public static final double BOB_OUT_MILLIS = 2000;
    /** Horizontal move, in milliseconds. */
    public static final double SLIDE_MILLIS = 3000;
    /** Vertical move back, in milliseconds. */
    public static final double BOB_BACK_MILLIS = 500;
    /** Period of the cage moves, in milliseconds. */
    public static final long PERIOD_MILLIS = 8000;

    /** Draws the next move with the v1 draw. */
    public static CageMove draw(RandomGenerator random) {
        return of(random.nextInt(3));
    }

    /** The move of the v1 random value {@code value} (0, 1 or 2). */
    public static CageMove of(int value) {
        if (value < 0 || value > 2) {
            throw new IllegalArgumentException("value must be 0, 1 or 2: " + value);
        }
        return new CageMove(value == 0 || value == 2, value == 1 || value == 2);
    }

    /**
     * Horizontal translation reached by a slide: away from the start when the cage is on the left side, back to
     * the start otherwise.
     */
    public static double slideTarget(Theme theme, boolean onLeftSide, double width) {
        return onLeftSide ? theme.slideOffset(width) : 0;
    }
}
