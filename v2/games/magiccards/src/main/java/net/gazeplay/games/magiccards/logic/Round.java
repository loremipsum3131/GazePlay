package net.gazeplay.games.magiccards.logic;

import java.util.random.RandomGenerator;

/**
 * Rules of a round (v1 {@code MagicCards} and {@code Card}): one card among {@code count} is the winner. A
 * fixation turns a card over for good. A wrong card counts nothing; the winning card counts one goal and ends the
 * round: the other cards leave the game and nothing can be turned any more.
 */
public final class Round {

    /** v1 {@code onGameStarted(3000)} at each round: the game area ignores the mouse for 3 s. */
    public static final int START_DELAY_MILLIS = 3000;
    /** v1 {@code playWinTransition(500, ...)}: delay before the win transition once the winner has grown. */
    public static final int WIN_TRANSITION_DELAY_MILLIS = 500;

    /** Result of a fixation on a card. */
    public enum Turn {
        /** The winning card: one goal, end of the round. */
        RIGHT,
        /** A wrong card: it shows a cross and fades out. */
        WRONG,
        /** A card already turned, or the round is won. */
        IGNORED
    }

    private final int winner;
    private final boolean[] turned;
    private boolean won;

    private Round(int count, int winner) {
        if (winner < 0 || winner >= count) {
            throw new IllegalArgumentException("No card " + winner + " among " + count);
        }
        this.turned = new boolean[count];
        this.winner = winner;
    }

    /** A new round: draws the winning card ({@code nextInt(count)}, the first draw of a v1 round). */
    public static Round deal(int count, RandomGenerator random) {
        return new Round(count, random.nextInt(count));
    }

    /** A round won with card {@code winner} (tests). */
    public static Round withWinner(int count, int winner) {
        return new Round(count, winner);
    }

    public int winner() {
        return winner;
    }

    public int count() {
        return turned.length;
    }

    public boolean isTurned(int card) {
        return turned[card];
    }

    public boolean won() {
        return won;
    }

    /** A complete fixation on {@code card}. */
    public Turn turn(int card) {
        if (won || turned[card]) {
            return Turn.IGNORED;
        }
        turned[card] = true;
        if (card != winner) {
            return Turn.WRONG;
        }
        won = true;
        return Turn.RIGHT;
    }
}
