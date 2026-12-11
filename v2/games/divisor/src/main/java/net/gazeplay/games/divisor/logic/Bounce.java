package net.gazeplay.games.divisor.logic;

/**
 * Movement of a target (v1 {@code Target.move}): every tick its centre moves by {@code (dx, dy)}; a step that
 * reaches a side of the area (within the radius) reverses the corresponding direction for the next tick.
 * The area is the one measured when the target was created, as in v1.
 */
public final class Bounce {

    private final double radius;
    private final double width;
    private final double height;
    private double x;
    private double y;
    private int dx;
    private int dy;

    /**
     * @param x      initial horizontal centre
     * @param y      initial vertical centre
     * @param dx     horizontal step per tick
     * @param dy     vertical step per tick
     * @param radius radius of the target
     * @param width  width of the area
     * @param height height of the area
     */
    public Bounce(double x, double y, int dx, int dy, double radius, double width, double height) {
        this.x = x;
        this.y = y;
        this.dx = dx;
        this.dy = dy;
        this.radius = radius;
        this.width = width;
        this.height = height;
    }

    /** Moves by one step (v1: one 10 ms key frame). */
    public void tick() {
        x += dx;
        y += dy;
        if (x <= radius || x >= width - radius) {
            dx = -dx;
        }
        if (y <= radius || y >= height - radius) {
            dy = -dy;
        }
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public int dx() {
        return dx;
    }

    public int dy() {
        return dy;
    }
}
