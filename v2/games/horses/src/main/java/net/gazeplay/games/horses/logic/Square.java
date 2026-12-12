package net.gazeplay.games.horses.logic;

/**
 * A square of the track (v1 {@code Square} and its subclasses, kept with their v1 behaviour): it knows the next and
 * previous squares, where a pawn stands on it, and the pawn stationed there.
 */
public class Square {

    /** What the squares tell the game. */
    public interface Game {

        /** v1 {@code endOfTurn}. */
        void endOfTurn();

        /** v1 {@code win}. */
        void win(Pawn pawn);
    }

    private Square next;
    private Square previous;
    private final double x;
    private final double y;
    /** v1 {@code stationnedPawn}. */
    protected Pawn stationed;
    protected final Game game;

    public Square(double x, double y, Game game) {
        this.x = x;
        this.y = y;
        this.game = game;
    }

    /** Where a pawn standing here is centred. */
    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public Square next() {
        return next;
    }

    void setNext(Square square) {
        next = square;
    }

    public Square previous() {
        return previous;
    }

    void setPrevious(Square square) {
        previous = square;
    }

    /** Next square for {@code pawn} (v1 {@code getNextSquare(Pawn)}). */
    protected Square nextFor(Pawn pawn) {
        return next;
    }

    /** Previous square for {@code pawn} (v1 {@code getPreviousSquare(Pawn)}). */
    protected Square previousFor(Pawn pawn) {
        return previous;
    }

    /** v1 {@code pawnLands}: an opponent is sent back home; a pawn of the same team makes the newcomer step back. */
    public void pawnLands(Pawn pawn) {
        if (stationed != null && stationed != pawn && stationed.team() != pawn.team()) {
            stationed.moveBackToStart();
        } else if (stationed != null) {
            pawn.moveToSquare(previous());
        }
        stationed = pawn;
        game.endOfTurn();
    }

    /** v1 {@code getDestination}: forwards, or backwards when bouncing off an occupied square. */
    public Square destination(Pawn pawn, int movementsLeft, int movementsTotal) {
        if (movementsLeft == movementsTotal) {
            stationed = null;
        }
        if ((movementsLeft > 0 && stationed == null) || (movementsLeft < 0 && stationed != null)) {
            return nextFor(pawn);
        }
        return previousFor(pawn);
    }

    /** v1 {@code canPawnMove}. */
    public boolean canPawnMove(int diceOutcome) {
        return true;
    }

    public boolean isOccupied() {
        return stationed != null;
    }

    /** v1 {@code StartSquare}: a team's own start square never sends its pawns back. */
    static final class Start extends Square {
        private final Team team;

        Start(double x, double y, Game game, Team team) {
            super(x, y, game);
            this.team = team;
        }

        @Override
        protected Square previousFor(Pawn pawn) {
            return pawn.team() == team ? this : super.previousFor(pawn);
        }
    }

    /** v1 {@code FinalPathStart}: the door of a team's final path. */
    static final class FinalPathStart extends Square {
        private final Team team;
        private final Square pathStart;

        FinalPathStart(double x, double y, Game game, Team team, Square pathStart) {
            super(x, y, game);
            this.team = team;
            this.pathStart = pathStart;
        }

        @Override
        protected Square nextFor(Pawn pawn) {
            return pawn.team() == team ? pathStart : next();
        }
    }

    /** v1 {@code FinalPathSquare}: entered only with its exact number, one square per throw. */
    static final class FinalPath extends Square {
        private final int requiredNumber;

        FinalPath(double x, double y, Game game, int requiredNumber) {
            super(x, y, game);
            this.requiredNumber = requiredNumber;
        }

        @Override
        public Square destination(Pawn pawn, int movementsLeft, int movementsTotal) {
            if (movementsLeft == movementsTotal) {
                pawn.cancelMovement();
                if (movementsTotal == requiredNumber) {
                    stationed = null;
                    return next();
                }
                return null;
            }
            return previous();
        }

        @Override
        public boolean canPawnMove(int diceOutcome) {
            return diceOutcome == requiredNumber && !next().isOccupied();
        }
    }

    /** v1 {@code FinishSquare}: the centre, which wins the game. */
    static final class Finish extends Square {
        Finish(double x, double y, Game game) {
            super(x, y, game);
        }

        @Override
        public void pawnLands(Pawn pawn) {
            game.win(pawn);
        }
    }
}
