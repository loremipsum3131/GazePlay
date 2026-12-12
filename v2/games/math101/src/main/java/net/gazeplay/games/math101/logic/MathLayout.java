package net.gazeplay.games.math101.logic;

/**
 * Places and sizes of v1 {@code Math101} for a game area of {@code width} x {@code height}: Biboule at the top
 * right, the blackboard at the top left, three cards on the bottom half (a 2 x 3 grid of which only the second
 * line is used).
 */
public record MathLayout(double width, double height) {

    /** v1 {@code zoom_factor} and {@code cardRatio}, floats. */
    private static final double ZOOM = 1.16f;
    private static final double CARD_RATIO = 0.8f;

    public double bibouleWidth() {
        return height / 2 + 50;
    }

    public double bibouleHeight() {
        return height / 2 - 50;
    }

    public double bibouleX() {
        return width - 50 - bibouleWidth();
    }

    public double bibouleY() {
        return 50;
    }

    /** Width of the blackboard: 45 % of the width, or the formula's width + 50 if it is wider. */
    public double boardWidth(double formulaWidth) {
        double board = width * 0.9 / 2;
        return board - 50 < formulaWidth ? formulaWidth + 50 : board;
    }

    public double boardHeight() {
        return height * 0.9 / 2 - 50;
    }

    /** Left of the blackboard: centred between the left side and Biboule. */
    public double boardX(double boardWidth) {
        return (bibouleX() - boardWidth) / 2;
    }

    public double boardY() {
        return height * 0.1 / 2;
    }

    public double cardHeight() {
        return height / 2 / ZOOM;
    }

    public double cardWidth() {
        return cardHeight() * CARD_RATIO;
    }

    /** Left of card {@code index} (0 to 2). */
    public double cardX(int index) {
        double box = width / 3;
        return (box - cardWidth()) / 2 + index * box;
    }

    /** Top of the cards. */
    public double cardY() {
        double box = height / 2;
        return (box - cardHeight()) / 2 + box / ZOOM;
    }
}
