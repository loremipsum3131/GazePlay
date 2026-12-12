package net.gazeplay.games.surviveagainstrobots;

import net.gazeplay.games.surviveagainstrobots.logic.Arena;

/**
 * v1 {@code SurviveAgainstRobotsVariant}, same order: the difficulty, and whether the player shoots in the
 * direction of the arrow keys or automatically at the nearest robot. Labels: {@code variant.<NAME>}.
 */
public enum SurviveAgainstRobotsVariant {
    DIFFICULTY_EASY_KEYBOARD(Arena.Difficulty.EASY, false),
    DIFFICULTY_NORMAL_KEYBOARD(Arena.Difficulty.NORMAL, false),
    DIFFICULTY_HARD_KEYBOARD(Arena.Difficulty.HARD, false),
    DIFFICULTY_EASY_AUTO_KEYBOARD(Arena.Difficulty.EASY, true),
    DIFFICULTY_NORMAL_AUTO_KEYBOARD(Arena.Difficulty.NORMAL, true),
    DIFFICULTY_HARD_AUTO_KEYBOARD(Arena.Difficulty.HARD, true);

    private final Arena.Difficulty difficulty;
    private final boolean automatic;

    SurviveAgainstRobotsVariant(Arena.Difficulty difficulty, boolean automatic) {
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
