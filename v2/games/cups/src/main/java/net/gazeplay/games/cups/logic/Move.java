package net.gazeplay.games.cups.logic;

/**
 * One step of the shuffle (v1 {@code Action}): the cup in cell ({@code fromX}, {@code fromY}) slides to cell
 * ({@code toX}, {@code toY}).
 */
public record Move(int fromX, int fromY, int toX, int toY) {
}
