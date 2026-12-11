package net.gazeplay.games.ninja.logic;

/**
 * A point of the game area (v1 {@code components.Position}).
 *
 * @param x horizontal coordinate
 * @param y vertical coordinate
 */
public record Position(double x, double y) {

    /** Euclidean distance to {@code other}. */
    public double distanceTo(Position other) {
        return Math.sqrt(Math.pow(x - other.x, 2) + Math.pow(y - other.y, 2));
    }
}
