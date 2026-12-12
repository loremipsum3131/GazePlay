package net.gazeplay.games.tictactoe.logic;

import java.util.random.RandomGenerator;

/**
 * The 3 x 3 board of v1 {@code TicTacToe}: cells hold 0 (empty), 1 (crosses, the first player) or 2 (noughts, the
 * second player or the computer). Cells are indexed [row][column].
 */
public final class TicTacToeBoard {

    /** Crosses: the first player. */
    public static final int CROSS = 1;
    /** Noughts: the second player or the computer. */
    public static final int NOUGHT = 2;

    /** State of the board, tested in the v1 order ({@code testgame}). */
    public enum Outcome {
        /** Three crosses in a line. */
        CROSSES_WIN,
        /** Three noughts in a line. */
        NOUGHTS_WIN,
        /** No line, no empty cell. */
        FULL,
        /** The game goes on. */
        ONGOING
    }

    private static final int[][][] LINES = {
        {{0, 0}, {0, 1}, {0, 2}}, {{1, 0}, {1, 1}, {1, 2}}, {{2, 0}, {2, 1}, {2, 2}},
        {{0, 0}, {1, 0}, {2, 0}}, {{0, 1}, {1, 1}, {2, 1}}, {{0, 2}, {1, 2}, {2, 2}},
        {{0, 0}, {1, 1}, {2, 2}}, {{0, 2}, {1, 1}, {2, 0}},
    };

    private final int[][] cells = new int[3][3];

    public int cell(int row, int column) {
        return cells[row][column];
    }

    public void set(int row, int column, int mark) {
        cells[row][column] = mark;
    }

    /** Empties the board. */
    public void clear() {
        for (int[] row : cells) {
            java.util.Arrays.fill(row, 0);
        }
    }

    /** v1 {@code testgame}: a line of crosses first, then a line of noughts, then a full board. */
    public Outcome outcome() {
        if (hasLine(CROSS)) {
            return Outcome.CROSSES_WIN;
        }
        if (hasLine(NOUGHT)) {
            return Outcome.NOUGHTS_WIN;
        }
        for (int[] row : cells) {
            for (int cell : row) {
                if (cell == 0) {
                    return Outcome.ONGOING;
                }
            }
        }
        return Outcome.FULL;
    }

    private boolean hasLine(int mark) {
        for (int[][] line : LINES) {
            if (cells[line[0][0]][line[0][1]] == mark && cells[line[1][0]][line[1][1]] == mark
                && cells[line[2][0]][line[2][1]] == mark) {
                return true;
            }
        }
        return false;
    }

    /**
     * v1 {@code robot}: the top left cell if it is empty, otherwise random cells until an empty one.
     *
     * @return {@code {row, column}}, or {@code null} when the board is full (v1 looped forever)
     */
    public int[] computerMove(RandomGenerator random) {
        if (hasNoEmptyCell()) {
            return null;
        }
        int row = 0;
        int column = 0;
        while (cells[row][column] != 0) {
            row = random.nextInt(3);
            column = random.nextInt(3);
        }
        return new int[] {row, column};
    }

    private boolean hasNoEmptyCell() {
        for (int[] row : cells) {
            for (int cell : row) {
                if (cell == 0) {
                    return false;
                }
            }
        }
        return true;
    }
}
