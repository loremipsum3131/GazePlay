package net.gazeplay.games.connect4.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The grid of v1 {@code Connect4}: 7 columns of 6 cells, row 0 at the top. Cells hold 0 (empty), 1 (the player,
 * red) or 2 (the computer, yellow).
 */
public final class Connect4Grid {

    public static final int COLUMNS = 7;
    public static final int ROWS = 6;
    /** The human player. */
    public static final int PLAYER = 1;
    /** The computer. */
    public static final int COMPUTER = 2;

    private static final int[][] DIRECTIONS = {{1, 0}, {1, -1}, {1, 1}, {0, 1}};

    private final int[][] cells = new int[COLUMNS][ROWS];

    /** Owner of a cell: 0, {@link #PLAYER} or {@link #COMPUTER}. */
    public int cell(int column, int row) {
        return cells[column][row];
    }

    /**
     * Drops a token of {@code player} in {@code column} (v1 {@code putToken}): it lands on the lowest empty cell.
     *
     * @return the row where it lands, or -1 if the column is full (nothing changes)
     */
    public int drop(int column, int player) {
        for (int row = ROWS - 1; row >= 0; row--) {
            if (cells[column][row] == 0) {
                cells[column][row] = player;
                return row;
            }
        }
        return -1;
    }

    /** Columns that are not full, left to right (v1 {@code getPossiblePlays}). */
    public List<Integer> possiblePlays() {
        List<Integer> plays = new ArrayList<>();
        for (int column = 0; column < COLUMNS; column++) {
            if (cells[column][0] == 0) {
                plays.add(column);
            }
        }
        return plays;
    }

    /** v1 {@code playIA}: a random column among those not full, or -1 when the grid is full. */
    public int computerPlay(RandomGenerator random) {
        List<Integer> plays = possiblePlays();
        return plays.isEmpty() ? -1 : plays.get(random.nextInt(plays.size()));
    }

    /** The owner of four tokens in a line (v1 {@code checkVictory}, same order of search), or 0. */
    public int winner() {
        for (int[] direction : DIRECTIONS) {
            int dx = direction[0];
            int dy = direction[1];
            for (int x = 0; x < COLUMNS; x++) {
                for (int y = 0; y < ROWS; y++) {
                    int lastX = x + 3 * dx;
                    int lastY = y + 3 * dy;
                    if (lastX >= 0 && lastX < COLUMNS && lastY >= 0 && lastY < ROWS) {
                        int owner = cells[x][y];
                        if (owner != 0 && owner == cells[x + dx][y + dy] && owner == cells[x + 2 * dx][y + 2 * dy]
                            && owner == cells[lastX][lastY]) {
                            return owner;
                        }
                    }
                }
            }
        }
        return 0;
    }

    /** Empties every cell (v1 {@code clearGrid}). */
    public void clear() {
        for (int[] column : cells) {
            java.util.Arrays.fill(column, 0);
        }
    }
}
