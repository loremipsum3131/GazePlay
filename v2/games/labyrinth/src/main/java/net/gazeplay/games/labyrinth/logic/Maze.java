package net.gazeplay.games.labyrinth.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The labyrinth: a grid of {@link #ROWS} x {@link #COLUMNS} cells, walls or free (v1 {@code Labyrinth}:
 * {@code nbBoxesLine} x {@code nbBoxesColumns}), and the order in which its free cells were dug (the animated
 * variants show that digging).
 */
public final class Maze {

    /** v1 {@code nbBoxesLine}. */
    public static final int ROWS = 4;
    /** v1 {@code nbBoxesColumns}. */
    public static final int COLUMNS = 6;

    /** A cell: row ({@code i}, y) and column ({@code j}, x). */
    public record Cell(int row, int column) {
    }

    private final boolean[][] walls;
    private final List<Cell> digOrder;

    private Maze(boolean[][] walls, List<Cell> digOrder) {
        this.walls = walls;
        this.digOrder = List.copyOf(digOrder);
    }

    /** A maze with the given walls ({@code walls[row][column]}), dug in no particular order (tests). */
    public static Maze of(boolean[][] walls) {
        if (walls.length != ROWS) {
            throw new IllegalArgumentException("Expected " + ROWS + " rows");
        }
        boolean[][] copy = new boolean[ROWS][];
        List<Cell> dug = new ArrayList<>();
        for (int row = 0; row < ROWS; row++) {
            if (walls[row].length != COLUMNS) {
                throw new IllegalArgumentException("Expected " + COLUMNS + " columns");
            }
            copy[row] = walls[row].clone();
            for (int column = 0; column < COLUMNS; column++) {
                if (!walls[row][column] && (row != 0 || column != 0)) {
                    dug.add(new Cell(row, column));
                }
            }
        }
        return new Maze(copy, dug);
    }

    /**
     * v1 {@code constructionWallMatrix}, draw for draw: every cell is a wall but the top left one; four goals are
     * dug in turn by a "robot" starting from a random free cell and walking randomly towards the goal. The v1
     * formula of the goals divides by {@code sqrt(4) - 2 = 0}: its NaN and infinite values put them in the four
     * corners (top left, bottom left, top right, bottom right), after two unused random draws each. Every free cell
     * is reachable from the top left one.
     */
    public static Maze generate(RandomGenerator random) {
        int rows = ROWS;
        int columns = COLUMNS;
        int[][] lab = new int[rows][columns];
        for (int[] line : lab) {
            java.util.Arrays.fill(line, 1);
        }
        lab[0][0] = 0;
        List<Cell> dug = new ArrayList<>();

        int goals = (int) (1.5 * Math.cbrt(columns * rows));
        int rmax = 10;
        int noise = (int) Math.sqrt(goals);
        for (int i = 0; i < goals; i++) {
            // v1 expressions kept as they are (integer division then a division by zero in double).
            int objX = (int) (rows * (i % (int) Math.sqrt(goals) / (Math.sqrt(goals) - 2)
                + (random.nextDouble() - 0.5) / noise));
            objX = Math.clamp(objX, 0, rows - 1);
            int objY = (int) (columns * ((int) (i / Math.sqrt(goals)) / (Math.sqrt(goals) - 2)
                + (random.nextDouble() - 0.5) / noise));
            objY = Math.clamp(objY, 0, columns - 1);
            int robX = objX;
            int robY = objY;
            while (lab[robX][robY] == 1) {
                robX = random.nextInt(rows);
                robY = random.nextInt(columns);
            }
            while (lab[objX][objY] == 1) {
                int r = random.nextInt(rmax);
                if (r == 0) { // moves away in x
                    if (robX > objX) {
                        if (robX != rows - 1) {
                            robX++;
                        }
                    } else if (robX != 0) {
                        robX--;
                    }
                } else if (r == 1) { // moves away in y
                    if (robY > objY) {
                        if (robY != columns - 1) {
                            robY++;
                        }
                    } else if (robY != 0) {
                        robY--;
                    }
                } else if (r < rmax / 2 + 1) { // comes closer in x
                    if (robX > objX) {
                        if (robX != 0) {
                            robX--;
                        }
                    } else if (robX != rows - 1) {
                        robX++;
                    }
                } else { // comes closer in y
                    if (robY > objY) {
                        if (robY != 0) {
                            robY--;
                        }
                    } else if (robY != columns - 1) {
                        robY++;
                    }
                }
                if (lab[robX][robY] == 1) {
                    dug.add(new Cell(robX, robY));
                }
                lab[robX][robY] = 0;
            }
        }
        boolean[][] walls = new boolean[rows][columns];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                walls[row][column] = lab[row][column] == 1;
            }
        }
        return new Maze(walls, dug);
    }

    /** Whether the cell is a wall. */
    public boolean isWall(int row, int column) {
        return walls[row][column];
    }

    /**
     * v1 {@code isFreeForMouse}: inside the grid (v1 only checked the upper bounds; callers check the lower ones)
     * and not a wall.
     */
    public boolean isFree(int row, int column) {
        return row >= 0 && column >= 0 && row < ROWS && column < COLUMNS && !walls[row][column];
    }

    /** The free cells other than the top left one, in the order they were dug. */
    public List<Cell> digOrder() {
        return Collections.unmodifiableList(digOrder);
    }
}
