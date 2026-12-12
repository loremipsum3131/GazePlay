package net.gazeplay.games.tictactoe.logic;

import org.junit.jupiter.api.Test;

import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;

class TicTacToeBoardTest {

    @Test
    void everyLineWins() {
        int[][][] lines = {
            {{0, 0}, {0, 1}, {0, 2}}, {{1, 0}, {1, 1}, {1, 2}}, {{2, 0}, {2, 1}, {2, 2}},
            {{0, 0}, {1, 0}, {2, 0}}, {{0, 1}, {1, 1}, {2, 1}}, {{0, 2}, {1, 2}, {2, 2}},
            {{0, 0}, {1, 1}, {2, 2}}, {{0, 2}, {1, 1}, {2, 0}},
        };
        for (int[][] line : lines) {
            for (int mark : new int[] {TicTacToeBoard.CROSS, TicTacToeBoard.NOUGHT}) {
                TicTacToeBoard board = new TicTacToeBoard();
                board.set(line[0][0], line[0][1], mark);
                board.set(line[1][0], line[1][1], mark);
                assertThat(board.outcome()).isEqualTo(TicTacToeBoard.Outcome.ONGOING);
                board.set(line[2][0], line[2][1], mark);
                assertThat(board.outcome()).isEqualTo(mark == TicTacToeBoard.CROSS
                    ? TicTacToeBoard.Outcome.CROSSES_WIN : TicTacToeBoard.Outcome.NOUGHTS_WIN);
            }
        }
    }

    @Test
    void crossesAreTestedFirstThenAFullBoard() {
        TicTacToeBoard board = full(new int[][] {{1, 1, 1}, {2, 2, 2}, {1, 2, 1}});
        assertThat(board.outcome()).isEqualTo(TicTacToeBoard.Outcome.CROSSES_WIN);
        assertThat(full(new int[][] {{1, 2, 1}, {1, 2, 2}, {2, 1, 1}}).outcome())
            .isEqualTo(TicTacToeBoard.Outcome.FULL);
    }

    @Test
    void theComputerTakesTheTopLeftCellFirstThenAnEmptyCell() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        TicTacToeBoard board = new TicTacToeBoard();
        assertThat(board.computerMove(random)).containsExactly(0, 0);
        board.set(0, 0, TicTacToeBoard.CROSS);
        for (int i = 0; i < 50; i++) {
            int[] move = board.computerMove(random);
            assertThat(board.cell(move[0], move[1])).isZero();
        }
        TicTacToeBoard fullBoard = full(new int[][] {{1, 2, 1}, {1, 2, 2}, {2, 1, 1}});
        assertThat(fullBoard.computerMove(random)).isNull();
        fullBoard.clear();
        assertThat(fullBoard.outcome()).isEqualTo(TicTacToeBoard.Outcome.ONGOING);
    }

    private static TicTacToeBoard full(int[][] marks) {
        TicTacToeBoard board = new TicTacToeBoard();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                board.set(row, column, marks[row][column]);
            }
        }
        return board;
    }
}
