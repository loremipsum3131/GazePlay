package net.gazeplay.games.sprintfinish.logic;

/** A direction of movement (v1: the strings "up", "down", "left", "right" and the arrow keys). */
public enum Direction {
    UP, DOWN, LEFT, RIGHT;

    boolean vertical() {
        return this == UP || this == DOWN;
    }
}
