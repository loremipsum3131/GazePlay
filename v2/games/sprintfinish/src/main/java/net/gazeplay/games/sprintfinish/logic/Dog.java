package net.gazeplay.games.sprintfinish.logic;

/** A dog chasing the cat (v1 {@code Cat} with {@code isACat = false}). */
public final class Dog {

    private final Box box;
    private final double startX;
    private final double startY;
    private double speed;
    private boolean canMove = true;

    Dog(Box box, double speed) {
        this.box = box;
        this.speed = speed;
        this.startX = box.x();
        this.startY = box.y();
    }

    public Box box() {
        return box;
    }

    /** Pixels per frame; slowed down while a switch charges. */
    public double speed() {
        return speed;
    }

    void setSpeed(double speed) {
        this.speed = speed;
    }

    /** False while the dog is looked at (or held by the helper key). */
    public boolean canMove() {
        return canMove;
    }

    void setCanMove(boolean canMove) {
        this.canMove = canMove;
    }

    /** v1: a dog hit by a moving wall or a closing door goes back to where it started. */
    void backToStart() {
        box.moveTo(startX, startY);
    }
}
