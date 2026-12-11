package net.gazeplay.games.memory.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DynamicDifficultyTest {

    @Test
    void theLevelGivesTheGridOfV1() {
        assertThat(Grid.forLevel(2)).isEqualTo(new Grid(2, 2));
        assertThat(Grid.forLevel(5)).isEqualTo(new Grid(2, 5));
        assertThat(Grid.forLevel(6)).isEqualTo(new Grid(3, 4));
        assertThat(Grid.forLevel(7)).isEqualTo(new Grid(2, 7));
        assertThat(Grid.forLevel(8)).isEqualTo(new Grid(4, 4));
        assertThat(Grid.forLevel(9)).isEqualTo(new Grid(3, 6));
        assertThat(Grid.forLevel(10)).isEqualTo(new Grid(4, 5));
        assertThat(Grid.forLevel(11)).isEqualTo(new Grid(2, 11));
        // The level is the number of pairs.
        for (int level : new int[] {2, 3, 4, 5, 6, 8, 9, 10, 11}) {
            assertThat(Grid.forLevel(level).pairs()).isEqualTo(level);
        }
    }

    @Test
    void onlyEveryThirdRoundDecides() {
        DynamicDifficulty difficulty = new DynamicDifficulty(20);
        Grid grid = difficulty.grid();
        grid = difficulty.roundFinished(2, grid);
        grid = difficulty.roundFinished(2, grid);
        assertThat(difficulty.level()).isEqualTo(2);
        grid = difficulty.roundFinished(4, grid);
        assertThat(difficulty.level()).isEqualTo(3);
        assertThat(grid).isEqualTo(new Grid(2, 3));
        assertThat(difficulty.levels()).containsExactly(2, 2, 2, 3);
    }

    @Test
    void onlyTheThirdRoundCounts() {
        DynamicDifficulty difficulty = new DynamicDifficulty(20);
        Grid grid = difficulty.grid();
        grid = difficulty.roundFinished(50, grid);
        grid = difficulty.roundFinished(50, grid);
        difficulty.roundFinished(3, grid);
        assertThat(difficulty.level()).isEqualTo(3);
    }

    @Test
    void manyTriesLowerTheLevelAndAMiddleScoreKeepsIt() {
        DynamicDifficulty difficulty = levelAfter(new int[] {2}, 20);
        assertThat(difficulty.level()).isEqualTo(3);
        // 2 x 3 < 7 < 2.5 x 3: unchanged.
        play(difficulty, 7);
        assertThat(difficulty.level()).isEqualTo(3);
        // 2.5 x 3 = 7.5: 8 tries lower it.
        play(difficulty, 8);
        assertThat(difficulty.level()).isEqualTo(2);
        // At 2 columns, it never goes lower.
        play(difficulty, 100);
        assertThat(difficulty.level()).isEqualTo(2);
    }

    @Test
    void sixJumpsToEightAndEightDropsToSix() {
        DynamicDifficulty difficulty = levelAfter(new int[] {2, 3, 4, 5}, 20);
        assertThat(difficulty.level()).isEqualTo(6);
        assertThat(difficulty.grid()).isEqualTo(new Grid(3, 4));
        play(difficulty, 12);
        assertThat(difficulty.level()).isEqualTo(8);
        assertThat(difficulty.grid()).isEqualTo(new Grid(4, 4));
        play(difficulty, 20);
        assertThat(difficulty.level()).isEqualTo(6);
    }

    @Test
    void theLevelGoesUpToElevenThenStopsRising() {
        DynamicDifficulty difficulty = levelAfter(new int[] {2, 3, 4, 5, 6, 8, 9, 10}, 20);
        assertThat(difficulty.level()).isEqualTo(11);
        assertThat(difficulty.grid()).isEqualTo(new Grid(2, 11));
        // 11 columns > 6: no higher level.
        play(difficulty, 11);
        assertThat(difficulty.level()).isEqualTo(11);
    }

    @Test
    void theLevelNeverAsksForMorePairsThanPictures() {
        // Memory Numbers: 10 pictures. v1 failed with an exception at level 11.
        DynamicDifficulty difficulty = levelAfter(new int[] {2, 3, 4, 5, 6, 8, 9, 10}, 10);
        assertThat(difficulty.level()).isEqualTo(10);
    }

    /** Plays three rounds, the last one with {@code tries} tries. */
    private static void play(DynamicDifficulty difficulty, int tries) {
        Grid grid = difficulty.grid();
        grid = difficulty.roundFinished(1000, grid);
        grid = difficulty.roundFinished(1000, grid);
        difficulty.roundFinished(tries, grid);
    }

    /** Plays perfect series of three rounds at each of the {@code levels}. */
    private static DynamicDifficulty levelAfter(int[] levels, int maxPairs) {
        DynamicDifficulty difficulty = new DynamicDifficulty(maxPairs);
        for (int level : levels) {
            assertThat(difficulty.level()).isEqualTo(level);
            play(difficulty, level);
        }
        return difficulty;
    }
}
