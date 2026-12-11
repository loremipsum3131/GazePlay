package net.gazeplay.games.magiccards;

/**
 * Size of the grid of cards (v1 {@code MagicCardsGameVariantGenerator}: {@code DimensionGameVariant} 2x2, 2x3,
 * 3x2 and 3x3, in that order, labelled {@code <width>x<height>}). The v1 launcher passed the variant's width as
 * the number of lines and its height as the number of columns. Labels: {@code variant.<NAME>}.
 */
public enum MagicCardsVariant {
    GRID_2X2(2, 2),
    GRID_2X3(2, 3),
    GRID_3X2(3, 2),
    GRID_3X3(3, 3);

    private final int lines;
    private final int columns;

    MagicCardsVariant(int lines, int columns) {
        this.lines = lines;
        this.columns = columns;
    }

    /** Number of lines of cards (v1 {@code DimensionGameVariant.getWidth()}). */
    public int lines() {
        return lines;
    }

    /** Number of columns of cards (v1 {@code DimensionGameVariant.getHeight()}). */
    public int columns() {
        return columns;
    }
}
