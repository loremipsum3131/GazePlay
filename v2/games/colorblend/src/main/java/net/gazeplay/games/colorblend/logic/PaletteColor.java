package net.gazeplay.games.colorblend.logic;

/**
 * The colours of the palette, in the v1 order: laid out by pairs, two per row from the top
 * ({@code colorGrid.addRow(i / 2, colors[i], colors[i + 1])}). Values of the JavaFX named colours used by v1
 * ({@code Color.RED}...).
 */
public enum PaletteColor {
    RED(0, 0, 255, 0, 0),
    ORANGE(0, 1, 255, 165, 0),
    GREEN(1, 0, 0, 128, 0),
    LIGHTBLUE(1, 1, 173, 216, 230),
    DARKBLUE(2, 0, 0, 0, 139),
    MAGENTA(2, 1, 255, 0, 255),
    PINK(3, 0, 255, 192, 203),
    WHITE(3, 1, 255, 255, 255),
    BLACK(4, 0, 0, 0, 0),
    YELLOW(4, 1, 255, 255, 0);

    private final int row;
    private final int column;
    private final int red;
    private final int green;
    private final int blue;

    PaletteColor(int row, int column, int red, int green, int blue) {
        this.row = row;
        this.column = column;
        this.red = red;
        this.green = green;
        this.blue = blue;
    }

    public Rgb rgb() {
        return Rgb.of8Bit(red, green, blue);
    }

    /** Row of the palette (0 at the top). */
    public int row() {
        return row;
    }

    /** Column of the palette (0 on the left). */
    public int column() {
        return column;
    }
}
