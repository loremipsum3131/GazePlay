package net.gazeplay.games.connect4.logic;

/**
 * Sizes of v1 {@code Connect4.updateSize} for a game area of {@code width} x {@code height}: the grid takes at most
 * 80 % of the width and 85 % of the height, centred horizontally, at the bottom; the column buttons fill the space
 * above it.
 */
public record Connect4Layout(double width, double height) {

    /** Side of a cell. */
    public double cellSize() {
        return Math.min(width * 0.8 / Connect4Grid.COLUMNS, height * 0.85 / Connect4Grid.ROWS);
    }

    public double gridWidth() {
        return cellSize() * Connect4Grid.COLUMNS;
    }

    public double gridHeight() {
        return cellSize() * Connect4Grid.ROWS;
    }

    /** Left of the grid. */
    public double gridX() {
        return (width - gridWidth()) / 2;
    }

    /** Top of the grid, also the height of the column buttons. */
    public double gridY() {
        return height - gridHeight();
    }

    /** v1 falling time of a token landing on {@code row}: 300 ms for the whole height. */
    public static double fallMillis(int row) {
        return 300.0 / Connect4Grid.ROWS * (row + 1);
    }
}
