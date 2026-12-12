package net.gazeplay.games.goosegame.logic;

import java.util.random.RandomGenerator;

/**
 * One throw of a die (v1 {@code DiceRoller.roll}), without JavaFX: the die spins from its rest position to
 * {@code (spinX, spinY)} degrees around the X then Y axes, then squares up to the nearest multiple of 90 degrees
 * {@code (restX, restY)}, which gives the face shown.
 *
 * @param spinX angle around the X axis at the end of the spin
 * @param spinY angle around the Y axis at the end of the spin
 * @param restX angle around the X axis once squared up
 * @param restY angle around the Y axis once squared up
 * @param face  value shown once the die is at rest, from 1 to 6
 */
public record DieRoll(int spinX, int spinY, int restX, int restY, int face) {

    /**
     * Throws a die. Draws four numbers, in the v1 order: turns around X (always 0: v1 {@code nextInt(1)}),
     * partial turn around X, turns around Y, partial turn around Y.
     */
    public static DieRoll roll(RandomGenerator random) {
        // v1: "between 2 and 3 turns plus 1 partial turn"; nextInt(1) is always 0, so exactly 2 turns.
        int spinX = (2 + random.nextInt(1)) * 360 + random.nextInt(360);
        int spinY = (2 + random.nextInt(1)) * 360 + random.nextInt(360);
        int restX = squareUp(spinX);
        int restY = squareUp(spinY);
        return new DieRoll(spinX, spinY, restX, restY, face(restX % 360, restY % 360));
    }

    /** Nearest multiple of 90 degrees; exactly half way (45) rounds down, as in v1. */
    static int squareUp(int angle) {
        int remainder = angle % 90;
        return angle - remainder + (remainder > 45 ? 90 : 0);
    }

    /**
     * Face shown by a die at rest (v1 table), from its X and Y angles modulo 360 (multiples of 90).
     *
     * @throws IllegalArgumentException if an angle is not 0, 90, 180 or 270
     */
    public static int face(int x, int y) {
        if (!isQuarterTurn(x) || !isQuarterTurn(y)) {
            throw new IllegalArgumentException("Not a rest position: " + x + ", " + y);
        }
        if (x == 90) {
            return 3;
        } else if (x == 270) {
            return 4;
        } else if (x == y) {
            return 1;
        } else if ((x == 180 && y == 0) || (x == 0 && y == 180)) {
            return 6;
        } else if ((x == 0 && y == 270) || (x == 180 && y == 90)) {
            return 2;
        } else {
            return 5;
        }
    }

    private static boolean isQuarterTurn(int angle) {
        return angle == 0 || angle == 90 || angle == 180 || angle == 270;
    }
}
