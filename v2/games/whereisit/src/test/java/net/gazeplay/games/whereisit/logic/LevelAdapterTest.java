package net.gazeplay.games.whereisit.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LevelAdapterTest {

    @Test
    void eightRightFirstChoicesRaiseTheLevel() {
        LevelAdapter levels = new LevelAdapter();
        int goals = playRounds(levels, 0, 8, 0);
        assertThat(levels.level()).isEqualTo(1);
        levels.beforeRound(goals);
        // replays 2: chance would be 8 right and 8 wrong; 8 right and 0 wrong is far from it.
        assertThat(levels.level()).isEqualTo(2);
    }

    @Test
    void theLevelIsEvaluatedEveryEightGoalsOnly() {
        LevelAdapter levels = new LevelAdapter();
        playRounds(levels, 0, 7, 0);
        for (int goals = 0; goals < 8; goals++) {
            levels.beforeRound(goals);
        }
        assertThat(levels.level()).isEqualTo(1);
    }

    @Test
    void theLevelStopsAtFive() {
        LevelAdapter levels = new LevelAdapter();
        int goals = 0;
        for (int evaluation = 0; evaluation < 10; evaluation++) {
            goals = playRounds(levels, goals, 8, 0);
            levels.beforeRound(goals);
        }
        assertThat(levels.level()).isEqualTo(LevelAdapter.MAX_LEVEL);
    }

    @Test
    void aRightChoiceAfterAWrongOneIsNotCounted() {
        LevelAdapter levels = new LevelAdapter();
        levels.wrongChosen();
        levels.rightChosen();
        levels.rightChosen();
        // right 1 (the second), wrong 1; replays 1: expected 4 and 4.
        assertThat(levels.chi2Observed()).isEqualTo((9.0 + 9.0) / 4);
    }

    @Test
    void chanceLikeResultsLowerTheLevel() {
        LevelAdapter levels = new LevelAdapter();
        int goals = playRounds(levels, 0, 8, 0);
        levels.beforeRound(goals);
        assertThat(levels.level()).isEqualTo(2);
        // 7 rounds right at the first choice, 1 round with the 8 wrong cards first: 7 right, 8 wrong, close to
        // what chance gives (8 and 8): the level goes down.
        goals = playRounds(levels, goals, 7, 0);
        for (int i = 0; i < 8; i++) {
            levels.wrongChosen();
        }
        levels.rightChosen();
        goals++;
        levels.beforeRound(goals);
        assertThat(levels.level()).isEqualTo(1);
    }

    @Test
    void manyEvaluationsWithoutLevelChangeDoNotFail() {
        // v1 threw an IndexOutOfBoundsException at the 4th evaluation in a row without level change.
        LevelAdapter levels = new LevelAdapter();
        int goals = 0;
        for (int evaluation = 0; evaluation < 12; evaluation++) {
            goals = playMixedRounds(levels, goals, 8);
            levels.beforeRound(goals);
            assertThat(levels.level()).isEqualTo(1);
        }
    }

    /** Rounds won at the first choice ({@code right}) or after a wrong one ({@code wrong}). */
    private static int playRounds(LevelAdapter levels, int goals, int right, int wrong) {
        for (int i = 0; i < right; i++) {
            levels.rightChosen();
        }
        for (int i = 0; i < wrong; i++) {
            levels.wrongChosen();
            levels.rightChosen();
        }
        return goals + right + wrong;
    }

    /** Alternately right at the first choice and after a wrong choice: 4 right, 4 wrong per 8 rounds. */
    private static int playMixedRounds(LevelAdapter levels, int goals, int rounds) {
        for (int i = 0; i < rounds; i++) {
            if (i % 2 == 0) {
                levels.rightChosen();
            } else {
                levels.wrongChosen();
                levels.rightChosen();
            }
        }
        return goals + rounds;
    }
}
