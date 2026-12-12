package net.gazeplay.games.order.logic;

/**
 * Rules of a round (v1 {@code Order.enter} and {@code handleAnswer}): the targets are numbered in the order in
 * which they appeared; each selection moves on to the next number, whether it was right or wrong.
 */
public final class OrderRound {

    /**
     * Result of a selection.
     *
     * @param correct the target was the next one expected
     * @param won     every target has now been selected
     */
    public record Outcome(boolean correct, boolean won) {
    }

    private final int targets;
    private int selected;

    public OrderRound(int targets) {
        if (targets <= 0) {
            throw new IllegalArgumentException("targets must be positive: " + targets);
        }
        this.targets = targets;
    }

    /**
     * Records the selection of the target numbered {@code number} (1 for the first that appeared). It is correct
     * when it is the next one expected; the round is won once every target has been selected (v1 checks the count
     * only: a wrong selection ends the round before).
     */
    public Outcome select(int number) {
        boolean correct = selected == number - 1;
        selected++;
        return new Outcome(correct, selected == targets);
    }

    /** Number of targets of the round. */
    public int targets() {
        return targets;
    }
}
