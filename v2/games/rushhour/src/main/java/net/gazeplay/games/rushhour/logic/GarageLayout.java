package net.gazeplay.games.rushhour.logic;

/**
 * Size and place of the ground (the garage and its wall, {@code WIDTH + 2} x {@code HEIGHT + 2} cells) in the game
 * area, as v1 {@code RushHour}: square cells of a whole number of pixels, the ground centred.
 *
 * @param cell side of a cell, in pixels (v1 {@code size})
 * @param x    left of the ground in the game area
 * @param y    top of the ground in the game area
 */
public record GarageLayout(int cell, double x, double y) {

    /** Layout for a game area of {@code width} x {@code height}. */
    public static GarageLayout of(double width, double height) {
        // v1: the height decides in a landscape area, the width otherwise.
        int cell = (int) (width > height ? height / (Garage.HEIGHT + 2) : width / (Garage.WIDTH + 2));
        return new GarageLayout(cell, width / 2 - groundWidth(cell) / 2d, height / 2 - groundHeight(cell) / 2d);
    }

    /** Width of the ground for cells of {@code cell} pixels. */
    public static int groundWidth(int cell) {
        return cell * (Garage.WIDTH + 2);
    }

    /** Height of the ground for cells of {@code cell} pixels. */
    public static int groundHeight(int cell) {
        return cell * (Garage.HEIGHT + 2);
    }

    /** Position in the ground of column (or row) {@code index} of the garage (v1 {@code setToX}). */
    public double position(int index) {
        return cell + index * (double) cell;
    }
}
