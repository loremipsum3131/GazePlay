package net.gazeplay.games.slidingpuzzle.logic;

/**
 * Sizes and places of v1 {@code SlidingPuzzle} for a game area of {@code width} x {@code height}: square tiles of
 * a third of the height divided by 1.33 (at least 30 px), in whole pixels, the grid starting at a ninth of the
 * width and 60 px above the first tile height.
 */
public record PuzzleLayout(double width, double height) {

    /** v1 {@code zoom_factor}, a float. */
    private static final double ZOOM = 1.33f;
    private static final int MIN_SIZE = 30;

    /** Side of a tile, in whole pixels (v1 {@code (int) computeCardHeight}). */
    public int tileSize() {
        double box = height / PuzzleBoard.SIZE;
        return (int) (box / ZOOM < MIN_SIZE ? MIN_SIZE : box / ZOOM);
    }

    /** Left of the tiles in {@code cell} (v1 {@code (int) computePositionX}). */
    public int x(int cell) {
        return (int) (width / PuzzleBoard.SIZE / 3 + (cell % PuzzleBoard.SIZE + 1) * (double) tileSize());
    }

    /** Top of the tiles in {@code cell} (v1 {@code (int) computePositionY}). */
    public int y(int cell) {
        return (int) ((cell / PuzzleBoard.SIZE + 1) * (double) tileSize() - 60);
    }
}
