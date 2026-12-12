package net.gazeplay.games.horses.logic;

/** A pawn (v1 {@code Pawn}): it walks square by square, each step animated by its {@link Mover}. */
public final class Pawn {

    /** How a pawn is shown moving. */
    public interface Mover {

        /** Moves the pawn's picture to be centred on ({@code x}, {@code y}), then runs {@code then}. */
        void moveTo(double x, double y, Runnable then);

        /** Moves the pawn's picture back to its place off the track. */
        void backToStart();
    }

    private final Team team;
    private final Square startSquare;
    private Mover mover;
    private Square currentSquare;
    private int lastThrow;
    private int movementsLeft;
    private int orientation;

    public Pawn(Team team, Square startSquare) {
        this.team = team;
        this.startSquare = startSquare;
    }

    public void setMover(Mover mover) {
        this.mover = mover;
    }

    public Team team() {
        return team;
    }

    /** Square where the pawn is, {@code null} off the track. */
    public Square currentSquare() {
        return currentSquare;
    }

    /** v1 {@code moveToSquare}: one step, then the rest of the movement. */
    public void moveToSquare(Square square) {
        currentSquare = square;
        mover.moveTo(square.x(), square.y(), this::step);
    }

    public void moveBackToStart() {
        currentSquare = null;
        mover.backToStart();
    }

    /** Enters the track on the team's start square (after a 6). */
    public void spawn() {
        moveToSquare(startSquare);
    }

    public boolean canMove(int diceOutcome) {
        return currentSquare.canPawnMove(diceOutcome);
    }

    public boolean isOnTrack() {
        return currentSquare != null;
    }

    private void step() {
        if (movementsLeft > 0) {
            Square destination = currentSquare.destination(this, movementsLeft * orientation, lastThrow);
            orientation = java.util.Objects.equals(destination, currentSquare.previous()) ? -1 : 1;
            if (destination != null) {
                // v1 counted the step once the animation had started; counted first here, the same since the next
                // step only comes when the animation ends (and correct with a mover that does not animate).
                movementsLeft--;
                moveToSquare(destination);
            } else {
                currentSquare.pawnLands(this);
            }
        } else {
            currentSquare.pawnLands(this);
        }
    }

    /** Moves {@code movements} squares (v1 {@code move(int)}). */
    public void move(int movements) {
        if (currentSquare == null) {
            currentSquare = startSquare;
        }
        movementsLeft = movements;
        lastThrow = movements;
        orientation = 1;
        step();
    }

    /** v1 {@code cancelMovement}. */
    public void cancelMovement() {
        movementsLeft = 0;
    }
}
