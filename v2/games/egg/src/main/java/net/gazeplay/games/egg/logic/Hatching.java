package net.gazeplay.games.egg.logic;

/**
 * Rules of the egg game (v1 {@code Egg.buildEvent}), without JavaFX: each completed fixation cracks the egg a
 * little more (the top shell fades out, and shrinks in the "ImageShrink" mode); the last one hatches it.
 */
public final class Hatching {

    /** What a completed fixation did. */
    public enum Step {
        /** The egg had already hatched: nothing happens. */
        NONE,
        /** An intermediate step: one goal reached, one more goal to reach, sound 1. */
        CRACK,
        /** The last step: the hatched picture is shown, one goal reached, sound 2, then the win transition. */
        HATCH
    }

    /** v1 shrink factor of the shells at each intermediate step. */
    static final double SHRINK_FACTOR = 0.9;

    private final int totalSteps;
    private final boolean shrink;
    private int turn;
    private double shellScale = 1;

    /**
     * @param totalSteps fixations needed to hatch (at least 2, as all v1 variants)
     * @param shrink     whether the shells shrink at each intermediate step
     */
    public Hatching(int totalSteps, boolean shrink) {
        if (totalSteps < 2) {
            throw new IllegalArgumentException("At least 2 steps: " + totalSteps);
        }
        this.totalSteps = totalSteps;
        this.shrink = shrink;
    }

    /** Whether a fixation can still count (v1 {@code turnNumber < totalNumberOfTurns}): shows the gauge. */
    public boolean accepting() {
        return turn < totalSteps;
    }

    /** Whether the egg has hatched. */
    public boolean hatched() {
        return !accepting();
    }

    /** Fixations completed so far. */
    public int turn() {
        return turn;
    }

    /** Applies a completed fixation. */
    public Step fixationCompleted() {
        if (turn < totalSteps - 1) {
            turn++;
            if (shrink) {
                shellScale = shellScale * SHRINK_FACTOR;
            }
            return Step.CRACK;
        }
        if (turn == totalSteps - 1) {
            turn++;
            return Step.HATCH;
        }
        return Step.NONE;
    }

    /**
     * Opacity of the top (intact) shell after the intermediate steps: {@code 1 - turn / (steps - 1)}, computed in
     * {@code float} as v1. Meaningful until the last intermediate step (0 then); the hatch hides the shells.
     */
    public double topShellOpacity() {
        int crackedTurns = Math.min(turn, totalSteps - 1);
        return 1 - crackedTurns / (float) (totalSteps - 1);
    }

    /** Scale of both shells (1, or 0.9 to the power of the intermediate steps in the shrink mode). */
    public double shellScale() {
        return shellScale;
    }
}
