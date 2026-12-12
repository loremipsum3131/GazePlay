package net.gazeplay.games.surviveagainstrobots;

import net.gazeplay.games.surviveagainstrobots.logic.Arena;

/**
 * v1 {@code SurviveAgainstRobotsMouseVariant}, same order: the difficulty, and whether the player shoots towards
 * the point looked at or automatically at the nearest robot. Labels: {@code variant.<NAME>}.
 */
public enum SurviveAgainstRobotsMouseVariant {
    DIFFICULTY_EASY_MOUSE(Arena.Difficulty.EASY, false),
    DIFFICULTY_NORMAL_MOUSE(Arena.Difficulty.NORMAL, false),
    DIFFICULTY_HARD_MOUSE(Arena.Difficulty.HARD, false),
    DIFFICULTY_EASY_AUTO_MOUSE(Arena.Difficulty.EASY, true),
    DIFFICULTY_NORMAL_AUTO_MOUSE(Arena.Difficulty.NORMAL, true),
    DIFFICULTY_HARD_AUTO_MOUSE(Arena.Difficulty.HARD, true);

    private final Arena.Difficulty difficulty;
    private final boolean automatic;

    SurviveAgainstRobotsMouseVariant(Arena.Difficulty difficulty, boolean automatic) {
        this.difficulty = difficulty;
        this.automatic = automatic;
    }

    Arena.Difficulty difficulty() {
        return difficulty;
    }

    boolean automatic() {
        return automatic;
    }
}
