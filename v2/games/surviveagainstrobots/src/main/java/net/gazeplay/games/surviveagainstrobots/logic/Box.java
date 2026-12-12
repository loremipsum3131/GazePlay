package net.gazeplay.games.surviveagainstrobots.logic;

/** A rectangle of the arena (v1 {@code Rectangle}): wall, player, robot, bullet or bonus. */
public class Box {

    double x;
    double y;
    private final double width;
    private final double height;
    /** v1 {@code gameContext.getChildren().contains(...)}: still drawn. */
    boolean onBoard = true;

    Box(double x, double y, double width, double height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }

    /** Whether it is still in the arena (drawn). */
    public boolean onBoard() {
        return onBoard;
    }

    /** v1 {@code isCollidingWithASpecificObstacle}. */
    boolean overlaps(double otherX, double otherY, double otherWidth, double otherHeight) {
        return otherX < x + width && otherX + otherWidth > x && otherY < y + height && otherY + otherHeight > y;
    }
}
