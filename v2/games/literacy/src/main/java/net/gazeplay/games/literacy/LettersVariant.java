package net.gazeplay.games.literacy;

/**
 * Size of the grid (v1 {@code LettersGameVariantGenerator}: {@code DimensionGameVariant(width, height)}, labelled
 * {@code "<width>x<height>"}, same order; the launcher passes width as the number of lines and height as the number
 * of columns). Labels: {@code variant.<NAME>}.
 */
public enum LettersVariant {
    SIZE_2X2(2, 2),
    SIZE_2X3(2, 3),
    SIZE_3X3(3, 3);

    private final int lines;
    private final int columns;

    LettersVariant(int lines, int columns) {
        this.lines = lines;
        this.columns = columns;
    }

    public int lines() {
        return lines;
    }

    public int columns() {
        return columns;
    }
}
