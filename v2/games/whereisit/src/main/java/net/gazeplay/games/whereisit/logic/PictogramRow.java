package net.gazeplay.games.whereisit.logic;

/**
 * Placement of the pictograms shown under the question (v1 {@code WhereIsIt.createQuestionTransition}): squares of
 * {@code width / (count + 1)}, at most 250 px, spaced by a tenth of their size, centred on the width, 100 px under
 * the question's baseline.
 *
 * @param count number of pictograms
 * @param width width of the game area (v1: of the screen, the game area in full screen)
 */
public record PictogramRow(int count, double width) {

    /** v1 {@code MAXSIZEPICTO}. */
    static final double MAX_SIZE = 250;
    /** v1: the pictograms are 100 px under the question's baseline. */
    static final double BELOW_QUESTION = 100;

    public PictogramRow {
        if (count <= 0 || !(width > 0)) {
            throw new IllegalArgumentException("Invalid row of " + count + " in " + width);
        }
    }

    /** Side of each pictogram. */
    public double size() {
        return Math.min(width / (count + 1), MAX_SIZE);
    }

    /** Left of pictogram {@code index}. */
    public double x(int index) {
        double shift = width / 2 - ((count / 2.0) * size() * 1.1);
        return shift + index * size() * 1.1;
    }

    /** Top of the pictograms, from the baseline of the question. */
    public static double y(double questionY) {
        return questionY + BELOW_QUESTION;
    }
}
