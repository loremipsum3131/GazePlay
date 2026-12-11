package net.gazeplay.games.rushhour.logic;

/**
 * A car of a level at its starting cell (v1 {@code new Car(x, y, l, h, color, direction, ...)}).
 *
 * @param x          starting column, 0 at the left of the garage
 * @param y          starting row, 0 at the top of the garage
 * @param width      width in cells (v1 {@code l})
 * @param height     height in cells (v1 {@code h})
 * @param horizontal whether the car moves left and right (v1 {@code direction}), otherwise up and down
 */
public record CarSpec(int x, int y, int width, int height, boolean horizontal) {

    public CarSpec {
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("Empty car: " + width + "x" + height);
        }
    }
}
