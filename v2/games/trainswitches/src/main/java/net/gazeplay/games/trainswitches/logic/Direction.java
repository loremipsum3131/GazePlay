package net.gazeplay.games.trainswitches.logic;

/** A side of a grid point (v1 strings {@code "up"}, {@code "down"}, {@code "left"}, {@code "right"}). */
public enum Direction {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    /** v1: the ends of a switch curve are a quarter of a cell away from its centre. */
    private static final double CURVE_END = 0.25;

    private final int dx;
    private final int dy;

    Direction(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    /** Horizontal offset, in cells, of the end of a switch curve on this side. */
    public double curveDx() {
        return dx * CURVE_END;
    }

    /** Vertical offset, in cells, of the end of a switch curve on this side. */
    public double curveDy() {
        return dy * CURVE_END;
    }
}
