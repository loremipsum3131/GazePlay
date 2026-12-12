package net.gazeplay.games.space.logic;

/** A rectangle of the game area, as the v1 {@code boundsInParent} of a node. */
public record Box(double x, double y, double width, double height) {

    /** JavaFX {@code Bounds.intersects}: touching edges count. */
    public boolean intersects(Box other) {
        return other.x + other.width >= x && other.y + other.height >= y
            && other.x <= x + width && other.y <= y + height;
    }
}
