package net.gazeplay.games.cups.logic;

/**
 * Sizes and positions of v1 ({@code CupsAndBalls.init}, {@code PositionCup.calculateXY}): the game area is a grid
 * of {@code cups} x {@code cups} cells; a cup is {@code height / cups} high and two thirds as wide, centred in its
 * cell, at whole pixels (v1 {@code java.awt.Point}).
 */
public final class CupLayout {

    /** v1 radius of the ball. */
    public static final double BALL_RADIUS = 20;
    /** v1 lift of a cup when it opens ({@code ballRadius * 8}), in pixels whatever the screen. */
    public static final double LIFT = BALL_RADIUS * 8;
    /** v1 size of the gauge, relative to the cup. */
    public static final double GAUGE_RATIO = 0.645;

    private final double width;
    private final double height;
    private final int cups;

    public CupLayout(double width, double height, int cups) {
        this.width = width;
        this.height = height;
        this.cups = cups;
    }

    public double cupWidth() {
        return height / (cups * 1.5);
    }

    public double cupHeight() {
        return height / cups;
    }

    /** Left edge of a cup in {@code column}. */
    public int x(int column) {
        double cell = width / cups;
        return (int) (cell * column + (cell - cupWidth()) / 2);
    }

    /** Top edge of a cup in {@code row}. */
    public int y(int row) {
        double cell = height / cups;
        return (int) (cell * row + (cell - cupHeight()) / 2);
    }

    /** Centre of the ball under a cup whose left edge is {@code cupX} (v1 {@code Ball.updatePosition}). */
    public double ballX(double cupX) {
        return cupX + cupWidth() / 2;
    }

    /** Centre of the ball under a cup whose top edge is {@code cupY}: near the rim. */
    public double ballY(double cupY) {
        return cupY + cupHeight() - 2 * BALL_RADIUS;
    }
}
