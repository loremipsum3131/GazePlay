package net.gazeplay.games.memory.logic;

/**
 * Position and size of the cards (v1 {@code Memory.createCards}): cards are 90 % of the height divided by the
 * number of lines, with a 3:4 ratio; the remaining width is spread evenly around them; lines are separated by
 * {@code gap} pixels (v1 {@code minHeight}).
 *
 * @param cardWidth  width of a card
 * @param cardHeight height of a card
 * @param spacingX   horizontal space between two cards (half of it before the first one)
 * @param gap        vertical space between two lines (half of it above the first one)
 */
public record CardLayout(double cardWidth, double cardHeight, double spacingX, double gap) {

    /** v1 {@code Memory.cardRatio}. */
    public static final double CARD_RATIO = 0.75;
    /** v1 initial {@code minHeight}. */
    public static final double GAP = 30;
    /** v1 {@code minHeight} once a grid of more than 2 lines has been played. */
    public static final double SMALL_GAP = 10;

    /** Layout of {@code grid} in a {@code width} x {@code height} game area, with {@code gap} between the lines. */
    public static CardLayout of(double width, double height, Grid grid, double gap) {
        double cardHeight = height * 0.9 / grid.lines();
        double cardWidth = cardHeight * CARD_RATIO;
        double spacingX = width / grid.columns() - cardWidth;
        return new CardLayout(cardWidth, cardHeight, spacingX, gap);
    }

    /** Left side of the cards of {@code column}. */
    public double x(int column) {
        return spacingX / 2 + (spacingX + cardWidth) * column;
    }

    /** Top side of the cards of {@code line}. */
    public double y(int line) {
        return gap / 2 + (gap + cardHeight) * line;
    }
}
