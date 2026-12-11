package net.gazeplay.games.sprintfinish.logic;

/**
 * A wall going back and forth (v1 {@code MovingWall}): one step of {@code speed} pixels every 16 ms (v1
 * {@code Timeline} of 16 ms), red while it moves, blue while it is held.
 */
public final class MovingWall {

    private final Box box;
    private final double speed;
    private final boolean vertical;
    private final double from;
    private final double to;
    private final boolean reversed;
    private boolean forward = true;
    private boolean canMove = true;
    private boolean running = true;
    private boolean red = true;

    /**
     * v1 {@code animationVertical(fromY, toY)} / {@code animationHorizontal(fromX, toX)}: the bounds are sorted,
     * {@code reversed} remembers that they were given from the far end.
     */
    MovingWall(Box box, double speed, boolean vertical, double start, double end) {
        this.box = box;
        this.speed = speed;
        this.vertical = vertical;
        this.reversed = start > end;
        this.from = Math.min(start, end);
        this.to = Math.max(start, end);
    }

    public Box box() {
        return box;
    }

    public boolean vertical() {
        return vertical;
    }

    /** Red (moving) or blue (held), as last drawn by a step. */
    public boolean red() {
        return red;
    }

    public boolean canMove() {
        return canMove;
    }

    void setCanMove(boolean canMove) {
        this.canMove = canMove;
    }

    /** False once looked at after the end of the level (v1 stopped its timelines). */
    public boolean running() {
        return running;
    }

    void stop() {
        running = false;
        canMove = false;
    }

    double speed() {
        return speed;
    }

    boolean forward() {
        return forward;
    }

    /** v1 bound checks, then one step; collision checks are done by the race before. */
    void advance() {
        double position = vertical ? box.y() : box.x();
        double size = vertical ? box.height() : box.width();
        if (forward) {
            if (reversed ? position + size >= to + size : position + size >= to) {
                forward = false;
            }
            position += speed;
        } else {
            if (position <= from) {
                forward = true;
            }
            position -= speed;
        }
        if (vertical) {
            box.setY(position);
        } else {
            box.setX(position);
        }
    }

    void setRed(boolean red) {
        this.red = red;
    }
}
