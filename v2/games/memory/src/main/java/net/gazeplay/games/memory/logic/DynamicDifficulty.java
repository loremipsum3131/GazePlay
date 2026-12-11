package net.gazeplay.games.memory.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Level of the dynamic variant (v1 {@code MemoryCard.onCorrectCardSelected}, "Dynamic" branch, and
 * {@code Memory.adaptLevel}). The game starts at level 2 (2 x 2); every third round, the number of tries of that
 * round (pairs found + mismatches) decides: at most 2 x level tries raises the level (6 jumps to 8), at least
 * 2.5 x level tries lowers it (8 drops to 6). The level is also the number of pairs of the grid.
 */
public final class DynamicDifficulty {

    /** v1 initial level ({@code Memory.level}). */
    public static final int INITIAL_LEVEL = 2;

    private final int maxPairs;
    private final List<Integer> results = new ArrayList<>();
    /** v1 {@code LevelsReport}: the level of each round, plus the new level after each decision. */
    private final List<Integer> levels = new ArrayList<>();
    private int level = INITIAL_LEVEL;

    /**
     * @param maxPairs number of distinct pictures available: the level never asks for more pairs (v1 failed with
     *                 an exception when Memory Numbers, which has 10 pictures, reached level 11)
     */
    public DynamicDifficulty(int maxPairs) {
        this.maxPairs = maxPairs;
    }

    /** Current level. */
    public int level() {
        return level;
    }

    /** Grid of the current level. */
    public Grid grid() {
        return Grid.forLevel(level);
    }

    /** The level of each round, and each new level decided (v1 {@code LevelsReport}). */
    public List<Integer> levels() {
        return List.copyOf(levels);
    }

    /**
     * Records a finished round played on {@code grid} with {@code tries} tries; returns the grid of the next round.
     */
    public Grid roundFinished(int tries, Grid grid) {
        levels.add(level);
        results.add(tries);
        if (results.size() % 3 == 0) {
            // v1 counted the same test three times: the level changes only when one of them holds.
            int next = level;
            if (tries <= 2 * level && grid.columns() <= 6) {
                next = level == 6 ? level + 2 : level + 1;
            } else if (tries >= 2.5 * level && grid.columns() > 2) {
                next = level == 8 ? level - 2 : level - 1;
            }
            if (Grid.forLevel(next).pairs() <= maxPairs) {
                level = next;
            }
            levels.add(level);
        }
        return grid();
    }
}
