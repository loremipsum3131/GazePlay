package net.gazeplay.games.moles.logic;

/**
 * Geometry of the field (v1 {@code Moles.initMoles} and {@code creationTableauPlacement}): ten holes at fixed
 * fractions of the game area. All sizes are computed once, at the start of the game, as in v1.
 *
 * @param width  width of the game area
 * @param height height of the game area
 */
public record FieldLayout(double width, double height) {

    /** Number of holes (v1 {@code nbHoles}). */
    public static final int HOLES = 10;

    private static final double[] X = {0.05, 0.382, 0.75, 0.22, 0.62, 0.468, 0.837, 0.059, 0.28, 0.67};
    private static final double[] Y = {0.190, 0.185, 0.097, 0.345, 0.29, 0.465, 0.42, 0.531, 0.63, 0.59};

    /** Width of a mole: 13 % of the area width. */
    public double moleWidth() {
        return width * 0.13;
    }

    /** Height of a mole: 14 % of the area height. */
    public double moleHeight() {
        return height * 0.14;
    }

    /** Distance a mole travels to come out of its hole: 16 % of the area height (v1 {@code distTrans}). */
    public double rise() {
        return height * 0.16;
    }

    /** Left edge of the mole of hole {@code hole}. */
    public double holeX(int hole) {
        return X[hole] * width;
    }

    /** Top edge of the hidden mole of hole {@code hole} (the mole out of its hole is {@link #rise()} higher). */
    public double holeY(int hole) {
        return Y[hole] * height + rise();
    }
}
