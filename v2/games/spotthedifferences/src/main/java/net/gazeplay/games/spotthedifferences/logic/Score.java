package net.gazeplay.games.spotthedifferences.logic;

/** Differences found in the current puzzle (v1 {@code numberDiffFound} / {@code totalNumberDiff}). */
public final class Score {

    private final int total;
    private int found;

    /** Score of a puzzle with {@code total} differences, none found. */
    public Score(int total) {
        if (total <= 0) {
            throw new IllegalArgumentException("total must be positive: " + total);
        }
        this.total = total;
    }

    /**
     * Counts a found difference.
     *
     * @return {@code true} if it was the last one (v1 {@code numberDiffFound == totalNumberDiff})
     */
    public boolean found() {
        if (found < total) {
            found++;
        }
        return found == total;
    }

    /** Number of differences found. */
    public int foundCount() {
        return found;
    }

    /** Number of differences of the puzzle. */
    public int total() {
        return total;
    }

    /** The v1 score text, {@code found/total}. */
    public String text() {
        return found + "/" + total;
    }
}
