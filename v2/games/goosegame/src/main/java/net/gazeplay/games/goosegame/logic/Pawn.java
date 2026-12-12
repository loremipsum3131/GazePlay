package net.gazeplay.games.goosegame.logic;

/** A pawn of the goose game (v1 {@code Pawn}), moved square by square by its {@link Mover}. */
public final class Pawn {

    /** How a pawn is shown moving. */
    public interface Mover {

        /**
         * Moves the pawn's picture to {@code square}, after a short pause if {@code first} (the first step of a
         * throw), then runs {@code then}.
         */
        void moveTo(Square square, boolean first, Runnable then);

        /** Puts the pawn's picture on {@code square} at once. */
        void place(Square square);
    }

    private final int number;
    private Mover mover;
    private Square currentSquare;
    private int turnsLeftToSkip;
    private int lastThrow;
    private int movementsLeft;
    private boolean movementStart;

    public Pawn(int number, Square start) {
        this.number = number;
        this.currentSquare = start;
    }

    public void setMover(Mover mover) {
        this.mover = mover;
    }

    /** Player number, from 1. */
    public int number() {
        return number;
    }

    public Square currentSquare() {
        return currentSquare;
    }

    public int lastThrow() {
        return lastThrow;
    }

    public int turnsLeftToSkip() {
        return turnsLeftToSkip;
    }

    /** v1 {@code reset}: back on the first square (sleep and prison are kept, as in v1). */
    public void reset(Square start) {
        currentSquare = start;
        mover.place(start);
    }

    /** Moves by {@code movements} squares, bouncing back from the last one. */
    public void move(int movements) {
        lastThrow = movements;
        movementsLeft = movements;
        movementStart = true;
        step();
    }

    private void step() {
        if (movementsLeft == 0) {
            currentSquare.pawnStays(this);
        } else if (movementsLeft > 0) {
            if (currentSquare.next() == null) {
                movementsLeft = -movementsLeft + 1;
                moveToSquare(currentSquare.previous());
            } else {
                movementsLeft--;
                moveToSquare(currentSquare.next());
            }
        } else {
            if (currentSquare.previous() == null) {
                movementsLeft = 0;
                currentSquare.pawnStays(this);
            } else {
                movementsLeft++;
                moveToSquare(currentSquare.previous());
            }
        }
    }

    /**
     * v1 {@code moveToSquare}: one step, then the rest of the movement. (v1 counted the step once the animation had
     * started; counted before here, the same since the next step only comes when the animation ends.)
     */
    public void moveToSquare(Square square) {
        currentSquare = square;
        boolean first = movementStart;
        movementStart = false;
        mover.moveTo(square, first, () -> {
            square.pawnPassesBy(this);
            step();
        });
    }

    public void skipTurns(int turns) {
        turnsLeftToSkip = turns;
    }

    public void imprison() {
        turnsLeftToSkip = -1;
    }

    public void free() {
        turnsLeftToSkip = 0;
    }

    public boolean isStuck() {
        return turnsLeftToSkip == -1;
    }

    /** v1 {@code isSleeping}: true (and one turn less to sleep) while the pawn sleeps. */
    public boolean isSleeping() {
        if (turnsLeftToSkip > 0) {
            turnsLeftToSkip--;
            return true;
        }
        return false;
    }
}
