package net.gazeplay.games.whereisit.logic;

/**
 * Level of the dynamic variant (v1 {@code WhereIsIt}: {@code level}, {@code lvlReplays}, {@code rightDecision},
 * {@code wrongDecision}, {@code firstWrong}, chi-squared test). Every 8 goals, a chi-squared test compares the
 * right first choices and the wrong choices with chance: clearly better than chance raises the level (up to
 * 5), chance-like lowers it (down to 1). v1 ran it for every WhereIsIt game, but only the dynamic variant uses
 * the level.
 */
public final class LevelAdapter {

    /** Goals between two evaluations. */
    static final int ROUNDS_PER_EVALUATION = 8;
    static final int MAX_LEVEL = 5;
    /** v1 theoretical chi-squared values; v1 only ever read the last one (see {@link #farFromChance}). */
    private static final java.util.List<Double> CHI2_THEORETICAL = java.util.List.of(3.84, 2.71, 1.32, 0.45);

    private int level = 1;
    private int replays = 1;
    private int right;
    private int wrong;
    private boolean firstWrong;

    /** Current level, from 1 to 5. */
    public int level() {
        return level;
    }

    /** v1 {@code launch}: called before each round with the number of goals reached so far. */
    public void beforeRound(int goalsReached) {
        if (goalsReached <= 0 || goalsReached % ROUNDS_PER_EVALUATION != 0) {
            return;
        }
        replays++;
        boolean randomness = farFromChance();
        if (randomness && right > wrong) {
            if (level < MAX_LEVEL) {
                level++;
            }
            reset();
        }
        if (!randomness && level > 1) {
            level--;
            reset();
        }
    }

    /** The card to find was chosen: a right decision unless a wrong card was chosen first in this round. */
    public void rightChosen() {
        if (!firstWrong) {
            right++;
        }
        firstWrong = false;
    }

    /** A wrong card was chosen. */
    public void wrongChosen() {
        wrong++;
        firstWrong = true;
    }

    /** v1 {@code chi2Obs}: chi-squared statistic of the right / wrong decisions against chance (p = 0.5). */
    double chi2Observed() {
        double expected = ROUNDS_PER_EVALUATION * replays * 0.5;
        return Math.pow(right - expected, 2) / expected + Math.pow(wrong - expected, 2) / expected;
    }

    /**
     * v1 {@code chi2decision} (its name for "far from chance" is "randomness"). v1 read the theoretical value at
     * index {@code replays > 4 ? replays - 1 : 3}, which threw an {@code IndexOutOfBoundsException} once four evaluations in a
     * row had left the level unchanged, and froze the game; the index is capped here, at the only value v1 used.
     */
    boolean farFromChance() {
        int index = Math.min(replays > 4 ? replays - 1 : 3, CHI2_THEORETICAL.size() - 1);
        return CHI2_THEORETICAL.get(index) <= chi2Observed();
    }

    private void reset() {
        right = 0;
        wrong = 0;
        replays = 1;
    }
}
