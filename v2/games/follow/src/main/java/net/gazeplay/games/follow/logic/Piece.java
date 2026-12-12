package net.gazeplay.games.follow.logic;

/**
 * A wall, a door or an item of the maze, as drawn.
 *
 * @param box  where it is
 * @param tile its picture
 */
public record Piece(Box box, Tile tile) {
}
