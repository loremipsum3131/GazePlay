package net.gazeplay.games.sprintfinish.logic;

import java.util.Objects;

/**
 * A rectangle of the course (v1: the {@code Rectangle} used as hitbox and drawn on screen). Its position changes,
 * its size does not. Boxes are compared by identity, as v1 compared its rectangles.
 */
public final class Box {

    /** What the box is (v1 had one class per kind, or a plain rectangle). */
    public enum Kind {
        CAT, DOG, BOWL, SWITCH, DOOR, WALL, MOVING_WALL, BORDER
    }

    private final Kind kind;
    private double x;
    private double y;
    private final double width;
    private final double height;

    Box(Kind kind, double x, double y, double width, double height) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public Kind kind() {
        return kind;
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

    void moveTo(double newX, double newY) {
        x = newX;
        y = newY;
    }

    void setX(double newX) {
        x = newX;
    }

    void setY(double newY) {
        y = newY;
    }

    /** v1 {@code isCollidingWithASpecificObstacle}: strict overlap (touching edges do not collide). */
    public boolean overlaps(Box other) {
        return overlaps(x, y, width, height, other);
    }

    static boolean overlaps(double x, double y, double width, double height, Box other) {
        return x < other.x + other.width && x + width > other.x
            && y < other.y + other.height && y + height > other.y;
    }

    /** v1 {@code distance}: between the top-left corners. */
    double distanceTo(Box other) {
        double dx = other.x - x;
        double dy = other.y - y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    @Override
    public String toString() {
        return kind + "[" + x + ", " + y + ", " + width + " x " + height + "]";
    }
}
