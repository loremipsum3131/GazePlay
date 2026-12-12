package net.gazeplay.games.slidingpuzzle.logic;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PuzzleLogicTest {

    @Test
    void aDealPutsEveryTileInItsOwnCell() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (int i = 0; i < 100; i++) {
            PuzzleBoard board = PuzzleBoard.deal(random);
            Set<Integer> cells = new HashSet<>();
            for (int tile = 1; tile <= 9; tile++) {
                cells.add(board.cell(tile));
            }
            assertThat(cells).hasSize(9).allMatch(cell -> cell >= 0 && cell < 9);
        }
    }

    @Test
    void everyDealCanBeSolvedAndIsNotSolvedYet() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (int i = 0; i < 200; i++) {
            PuzzleBoard board = PuzzleBoard.deal(random);
            assertThat(board.solvable()).isTrue();
            assertThat(board.solved()).isFalse();
        }
    }

    @Test
    void solvabilityFollowsTheParityRule() {
        // Solved board, then the empty square moved twice: solvable.
        PuzzleBoard solved = PuzzleBoard.of(0, 1, 2, 3, 4, 5, 6, 7, 8);
        assertThat(solved.solvable()).isTrue();
        solved.move(8);
        solved.move(5);
        assertThat(solved.solvable()).isTrue();
        // Tiles 1 and 2 swapped, empty square in its cell: the classic impossible puzzle.
        assertThat(PuzzleBoard.of(1, 0, 2, 3, 4, 5, 6, 7, 8).solvable()).isFalse();
    }

    @Test
    void onlyTilesNextToTheEmptySquareMove() {
        // Empty square in the middle (cell 4); tile 1 in cell 0 ... tile 4 in cell 3, tile 5 in cell 8.
        PuzzleBoard board = PuzzleBoard.of(0, 1, 2, 3, 8, 5, 6, 7, 4);
        assertThat(board.canMove(2)).isTrue();
        assertThat(board.canMove(4)).isTrue();
        assertThat(board.canMove(6)).isTrue();
        assertThat(board.canMove(8)).isTrue();
        assertThat(board.canMove(1)).isFalse();
        assertThat(board.canMove(5)).isFalse();
        assertThat(board.canMove(9)).isFalse();
        board.move(6);
        assertThat(board.cell(6)).isEqualTo(4);
        assertThat(board.cell(9)).isEqualTo(5);
        assertThat(board.canMove(5)).isTrue();
        assertThatThrownBy(() -> board.move(1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void noWrapAroundBetweenRows() {
        // Empty square in cell 3 (row 1, left); tile 3 in cell 2 (row 0, right) is not its neighbour.
        PuzzleBoard board = PuzzleBoard.of(0, 1, 2, 8, 4, 5, 6, 7, 3);
        assertThat(board.canMove(3)).isFalse();
    }

    @Test
    void solvedWhenEveryTileIsHome() {
        PuzzleBoard board = PuzzleBoard.of(0, 1, 2, 3, 4, 5, 6, 8, 7);
        assertThat(board.solved()).isFalse();
        board.move(8);
        assertThat(board.solved()).isTrue();
    }

    @Test
    void v1Layout() {
        PuzzleLayout layout = new PuzzleLayout(1280, 800);
        // 800 / 3 / 1.33f = 200.5 -> 200.
        assertThat(layout.tileSize()).isEqualTo(200);
        assertThat(layout.x(0)).isEqualTo(342);
        assertThat(layout.x(2)).isEqualTo(742);
        assertThat(layout.y(0)).isEqualTo(140);
        assertThat(layout.y(8)).isEqualTo(540);
        assertThat(new PuzzleLayout(100, 100).tileSize()).isEqualTo(30);
    }
}
