package net.gazeplay.games.cups.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Rules of a round (v1 {@code CupsAndBalls} and {@code Cup}): the ball is shown under its cup, the cups are
 * shuffled, then, after a pause, the player chooses a cup. A wrong cup opens and stays open; the right cup
 * reveals the ball, opens all the other cups and wins the round. No cup can be chosen before the pause ends.
 */
public final class Round {

    /** v1 duration of the opening of a cup (and of each half of the first show), not scaled by the speed. */
    public static final int OPEN_MILLIS = 1000;
    /** v1 duration of a move of the shuffle at animation speed 1. */
    public static final int MOVE_MILLIS = 1000;
    /** v1 {@code onGameStarted(2000)}: pause after the shuffle before the cups can be chosen. */
    public static final int SETTLE_MILLIS = 2000;

    /** Steps of a round. */
    public enum Phase {
        /** The cup hiding the ball rises and comes down. */
        SHOWING,
        /** The cups move. */
        SHUFFLING,
        /** Pause after the shuffle. */
        SETTLING,
        /** The player may choose a cup. */
        CHOOSING,
        /** The right cup was chosen. */
        WON
    }

    /** Result of a choice. */
    public enum Choice {
        /** The cup hides the ball: one goal. */
        RIGHT,
        /** An empty cup: it opens, nothing counts. */
        WRONG,
        /** Not a time to choose, or a cup already open. */
        IGNORED
    }

    private final int ballCup;
    private final boolean[] open;
    private final List<Integer> openedByWin = new ArrayList<>();
    private Phase phase = Phase.SHOWING;

    private Round(int cups, int ballCup) {
        this.open = new boolean[cups];
        this.ballCup = ballCup;
    }

    /** A new round: draws the cup hiding the ball ({@code nextInt(cups)}, the first draw of a v1 round). */
    public static Round deal(int cups, RandomGenerator random) {
        return new Round(cups, random.nextInt(cups));
    }

    /** A round with the ball under {@code ballCup} (tests). */
    public static Round withBallUnder(int cups, int ballCup) {
        if (ballCup < 0 || ballCup >= cups) {
            throw new IllegalArgumentException("No cup " + ballCup + " among " + cups);
        }
        return new Round(cups, ballCup);
    }

    public int ballCup() {
        return ballCup;
    }

    public Phase phase() {
        return phase;
    }

    /** The first show ended: the shuffle starts. */
    public void shown() {
        advance(Phase.SHOWING, Phase.SHUFFLING);
    }

    /** The last move ended: the pause starts. */
    public void shuffled() {
        advance(Phase.SHUFFLING, Phase.SETTLING);
    }

    /** The pause ended: the player may choose. */
    public void settled() {
        advance(Phase.SETTLING, Phase.CHOOSING);
    }

    private void advance(Phase from, Phase to) {
        if (phase != from) {
            throw new IllegalStateException("Expected " + from + ", was " + phase);
        }
        phase = to;
    }

    /** Whether {@code cup} can be chosen now. */
    public boolean selectable(int cup) {
        return phase == Phase.CHOOSING && !open[cup];
    }

    public boolean isOpen(int cup) {
        return open[cup];
    }

    /** The player chose {@code cup} (a full fixation on it). */
    public Choice choose(int cup) {
        if (!selectable(cup)) {
            return Choice.IGNORED;
        }
        open[cup] = true;
        if (cup != ballCup) {
            return Choice.WRONG;
        }
        phase = Phase.WON;
        // v1 openAllIncorrectCups: every empty cup still closed opens.
        for (int other = 0; other < open.length; other++) {
            if (!open[other]) {
                open[other] = true;
                openedByWin.add(other);
            }
        }
        return Choice.RIGHT;
    }

    /** Empty cups the win opened (still closed before), in cup order. */
    public List<Integer> openedByWin() {
        return List.copyOf(openedByWin);
    }
}
