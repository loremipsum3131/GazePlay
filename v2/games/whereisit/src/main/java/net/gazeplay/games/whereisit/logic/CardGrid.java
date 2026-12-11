package net.gazeplay.games.whereisit.logic;

/**
 * Placement of the cards (v1 {@code GameSizingComputer} without the 4:3 option, which no game used): the cards
 * share the upper 90 % of the game area, row by row; the lower 10 % holds the question.
 *
 * @param rows    v1 "width" of the variant (first number of its label)
 * @param columns v1 "height" of the variant (second number of its label)
 * @param width   width of the game area
 * @param height  height of the game area
 */
public record CardGrid(int rows, int columns, double width, double height) {

    /** Part of the height used by the cards. */
    static final double CARDS_HEIGHT_RATIO = 0.9;

    public CardGrid {
        if (rows <= 0 || columns <= 0 || !(width > 0) || !(height > 0)) {
            throw new IllegalArgumentException("Invalid grid " + rows + "x" + columns + " in " + width + "x" + height);
        }
    }

    public int cards() {
        return rows * columns;
    }

    public double cardWidth() {
        return width / columns;
    }

    public double cardHeight() {
        return height * CARDS_HEIGHT_RATIO / rows;
    }

    /** Left of card {@code index} (cards are numbered row by row). */
    public double x(int index) {
        return cardWidth() * (index % columns);
    }

    /** Top of card {@code index}. */
    public double y(int index) {
        int row = index / columns;
        return cardHeight() * row;
    }

    /** v1 {@code onCorrectCardSelected}: scale of the found card's picture, so that it covers the game area. */
    public double zoom() {
        return Math.max(width / cardWidth(), height / cardHeight());
    }

    /** Horizontal move of the found card's picture, to the centre of the game area. */
    public double zoomShiftX(int index) {
        return -x(index) + (width - cardWidth()) / 2;
    }

    /** Vertical move of the found card's picture, to the centre of the game area. */
    public double zoomShiftY(int index) {
        return -y(index) + (height - cardHeight()) / 2;
    }

    /**
     * v1 {@code createQuestionTransition}: left of the question, from the width of its text measured in the
     * default font (v1 measured it before its style applied the 60 px font, so the text is roughly centred).
     */
    public double questionX(double measuredWidth) {
        return width / 2 - measuredWidth * 2;
    }

    /** Baseline of the question, from the height of its text measured in the default font. */
    public double questionY(double measuredHeight) {
        return height / 2 - measuredHeight / 2;
    }

    /** Vertical move of the question at the end of its display, under the cards. */
    public double questionDrop(double measuredHeight) {
        return CARDS_HEIGHT_RATIO * height - questionY(measuredHeight) + measuredHeight * 3;
    }
}
