package net.gazeplay.games.rockpaperscissors.logic;

import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * Rules and scores of a game (v1 {@code RockPaperScissorsGame}).
 * <ul>
 *   <li>Visible opponent: its sign is drawn at the start of each round; a sign that beats it wins the round, any
 *       other sign is only removed (the player tries again). The game ends when the player has won
 *       {@code roundsToWin} rounds.</li>
 *   <li>Hidden opponent: its sign is drawn when the player chooses; win, loss or draw. The game ends when either
 *       side has won {@code roundsToWin} rounds.</li>
 * </ul>
 */
public final class Match {

    /** What a choice of the player leads to. */
    public enum Outcome {
        /** Visible opponent: the sign does not beat the opponent's, only this button goes away. */
        NOT_A_WIN,
        /** The player wins the round, the game goes on. */
        ROUND_WON,
        /** The player wins the round and the game. */
        GAME_WON,
        /** Hidden opponent: the round is a draw. */
        DRAW,
        /** Hidden opponent: the opponent wins the round, the game goes on. */
        ROUND_LOST,
        /** Hidden opponent: the opponent wins the round and the game. */
        GAME_LOST;

        /** Whether the round is over (the buttons stop reacting until the next one). */
        public boolean endsRound() {
            return this != NOT_A_WIN;
        }
    }

    private final boolean opponentVisible;
    private final int roundsToWin;
    private final RandomGenerator random;
    private int playerScore;
    private int opponentScore;
    private HandSign opponentSign = HandSign.UNKNOWN;

    /**
     * @param opponentVisible whether the opponent shows its sign before the player chooses
     * @param roundsToWin     rounds to win to end the game (at least 1)
     * @param random          draws of the opponent
     */
    public Match(boolean opponentVisible, int roundsToWin, RandomGenerator random) {
        if (roundsToWin < 1) {
            throw new IllegalArgumentException("roundsToWin must be positive: " + roundsToWin);
        }
        this.opponentVisible = opponentVisible;
        this.roundsToWin = roundsToWin;
        this.random = Objects.requireNonNull(random, "random");
    }

    /** v1 {@code launch}: the opponent's sign of a new round, {@link HandSign#UNKNOWN} while hidden. */
    public HandSign newRound() {
        opponentSign = opponentVisible ? HandSign.draw(random) : HandSign.UNKNOWN;
        return opponentSign;
    }

    /**
     * The player chooses {@code sign} (v1 handler of the buttons): with a hidden opponent, its sign is drawn now
     * (read it with {@link #opponentSign()}).
     */
    public Outcome choose(HandSign sign) {
        if (opponentVisible) {
            return sign.fight(opponentSign) >= 1 ? playerWins() : Outcome.NOT_A_WIN;
        }
        opponentSign = HandSign.draw(random);
        return switch (sign.fight(opponentSign)) {
            case 1 -> playerWins();
            case -1 -> {
                opponentScore++;
                yield opponentScore == roundsToWin ? Outcome.GAME_LOST : Outcome.ROUND_LOST;
            }
            default -> Outcome.DRAW;
        };
    }

    private Outcome playerWins() {
        playerScore++;
        return playerScore == roundsToWin ? Outcome.GAME_WON : Outcome.ROUND_WON;
    }

    /** Sign of the opponent in the current round. */
    public HandSign opponentSign() {
        return opponentSign;
    }

    /** Rounds won by the player. */
    public int playerScore() {
        return playerScore;
    }

    /** Rounds won by the opponent (always 0 when it is visible). */
    public int opponentScore() {
        return opponentScore;
    }

    /** Rounds to win to end the game. */
    public int roundsToWin() {
        return roundsToWin;
    }

    /** Whether the opponent shows its sign before the player chooses. */
    public boolean opponentVisible() {
        return opponentVisible;
    }
}
