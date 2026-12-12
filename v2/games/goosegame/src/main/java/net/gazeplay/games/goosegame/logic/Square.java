package net.gazeplay.games.goosegame.logic;

/**
 * A square of the goose track (v1 {@code Square} and its subclasses, with their v1 behaviour): what happens when a
 * pawn stops on it or passes by.
 */
public class Square {

    /** What the squares tell the game. */
    public interface Game {

        /** v1 {@code endOfTurn}. */
        void endOfTurn();

        /** v1 {@code winner}. */
        void winner(Pawn pawn);

        /** v1 {@code showMessage}: the text of {@code key} with its {@code %d} replaced by {@code values}. */
        void message(String key, Object... values);

        /** v1 {@code playMovementSound}. */
        void movementSound();
    }

    private Square next;
    private final Square previous;
    protected final int number;
    private final double x;
    private final double y;
    protected final Game game;

    public Square(int number, double x, double y, Square previous, Game game) {
        this.number = number;
        this.x = x;
        this.y = y;
        this.previous = previous;
        this.game = game;
    }

    public int number() {
        return number;
    }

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

    /** The pawn ends its move here. */
    protected void pawnStays(Pawn pawn) {
        game.endOfTurn();
    }

    /** The pawn arrives here, whether it stops or not. */
    protected void pawnPassesBy(Pawn pawn) {
        game.movementSound();
    }

    /** v1 {@code BridgeSquare}: square 7 leads to square 32. */
    static final class Bridge extends Square {
        private Square destination;

        Bridge(int number, double x, double y, Square previous, Game game) {
            super(number, x, y, previous, game);
        }

        void setDestination(Square square) {
            destination = square;
        }

        @Override
        protected void pawnStays(Pawn pawn) {
            game.message("message.bridge", pawn.number(), destination.number);
            pawn.moveToSquare(destination);
        }
    }

    /** v1 {@code EndSquare}: the last square wins. */
    static final class End extends Square {
        End(int number, double x, double y, Square previous, Game game) {
            super(number, x, y, previous, game);
        }

        @Override
        protected void pawnStays(Pawn pawn) {
            game.winner(pawn);
        }
    }

    /** v1 {@code PrisonSquare}: the pawn stays until another one passes by. */
    static final class Prison extends Square {
        private final String messageKey;
        private Pawn locked;

        Prison(int number, double x, double y, Square previous, Game game, String messageKey) {
            super(number, x, y, previous, game);
            this.messageKey = messageKey;
        }

        @Override
        protected void pawnStays(Pawn pawn) {
            game.message(messageKey, pawn.number());
            pawn.imprison();
            locked = pawn;
            game.endOfTurn();
        }

        @Override
        protected void pawnPassesBy(Pawn pawn) {
            if (locked != null) {
                locked.free();
                game.message("message.freed", pawn.number(), locked.number());
                locked = null;
            }
            game.movementSound();
        }
    }

    /** v1 {@code RepeatSquare} (the geese): the pawn moves again by its last throw. */
    static final class Repeat extends Square {
        Repeat(int number, double x, double y, Square previous, Game game) {
            super(number, x, y, previous, game);
        }

        @Override
        protected void pawnStays(Pawn pawn) {
            pawn.move(pawn.lastThrow());
            game.message("message.repeat");
        }
    }

    /** v1 {@code RestartSquare} (death): back to the first square. */
    static final class Restart extends Square {
        private final Square first;

        Restart(int number, double x, double y, Square previous, Game game, Square first) {
            super(number, x, y, previous, game);
            this.first = first;
        }

        @Override
        protected void pawnStays(Pawn pawn) {
            pawn.moveToSquare(first);
            game.message("message.restart");
        }
    }

    /** v1 {@code SkipSquare} (the inn): the pawn sleeps for some turns. */
    static final class Skip extends Square {
        private final int turns;

        Skip(int number, double x, double y, Square previous, Game game, int turns) {
            super(number, x, y, previous, game);
            this.turns = turns;
        }

        @Override
        protected void pawnStays(Pawn pawn) {
            pawn.skipTurns(turns);
            game.message("message.sleep", pawn.number(), turns);
            game.endOfTurn();
        }
    }
}
