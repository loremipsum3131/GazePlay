package net.gazeplay.games.dottodot.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Rules of v1 DotToDot ({@code DotToDot} and {@code DotEntity.drawTheLine}): the dots are joined in the order of their
 * numbers, then the last one to the first, which completes the figure. Any other dot is a failure. In the dynamic
 * variants, every third figure the level goes up if none of the last three figures had more than one failure, and
 * down otherwise (levels 1 to 7 once left, starting at 0).
 */
public final class DotRules {

    /** What a fixation on a dot does. */
    public enum Result {
        /** The next dot: a line joins it to the previous one. */
        LINE,
        /** The first dot while nothing is joined yet: it turns red. */
        FIRST_AGAIN,
        /** The first dot after the last one: the figure is complete. */
        CLOSED,
        /** Any other dot: a failure, counted for the dynamic level. */
        FAIL,
        /**
         * Dot 2 while the completed figure is still shown: v1 failed on it (the list of dots was already emptied),
         * so nothing happens.
         */
        IGNORED
    }

    private static final int MAX_LEVEL = Figures.LEVELS - 1;

    private final boolean dynamic;
    private int level;
    private int fails;
    private final List<Integer> failsPerFigure = new ArrayList<>();
    private int completed;
    private int previous = 1;
    private int dotCount;
    private boolean cleared;

    public DotRules(boolean dynamic) {
        this.dynamic = dynamic;
    }

    /** v1 {@code launch}: a random level (0 to 7) in the static variants, the current one in the dynamic ones. */
    public int chooseLevel(RandomGenerator random) {
        if (!dynamic) {
            level = random.nextInt(Figures.LEVELS);
        }
        return level;
    }

    /** A new figure of {@code dots} dots is shown. */
    public void newFigure(int dots) {
        dotCount = dots;
        cleared = false;
    }

    /** Fixation completed on dot {@code number} (1 for the first). */
    public Result select(int number) {
        if (number != 1 && number - 1 == previous) {
            if (cleared) {
                return Result.IGNORED;
            }
            previous = number;
            return Result.LINE;
        }
        if (number == 1 && previous == 1) {
            return Result.FIRST_AGAIN;
        }
        if (number == 1 && !cleared && previous == dotCount) {
            close();
            return Result.CLOSED;
        }
        fails++;
        return Result.FAIL;
    }

    private void close() {
        completed++;
        failsPerFigure.add(fails);
        fails = 0;
        if (dynamic && completed % 3 == 0) {
            boolean easy = true;
            for (int i = 1; i <= 3; i++) {
                if (failsPerFigure.get(completed - i) > 1) {
                    easy = false;
                }
            }
            if (easy && level < MAX_LEVEL) {
                level++;
            }
            if (!easy && level > 1) {
                level--;
            }
        }
        previous = 1;
        // v1 emptied its list of dots while the completed figure stays on screen until the win transition ends.
        cleared = true;
    }

    /** Current level. */
    public int level() {
        return level;
    }

    /** Failures of the current figure. */
    public int fails() {
        return fails;
    }
}
