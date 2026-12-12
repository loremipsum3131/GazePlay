package net.gazeplay.games.follow.logic;

/**
 * A rectangle of the game area (v1 {@code Rectangle} of a wall, a door or an item), in pixels.
 *
 * @param x      left
 * @param y      top
 * @param width  width
 * @param height height
 */
public record Box(double x, double y, double width, double height) {
}
