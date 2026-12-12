package net.gazeplay.games.slidingpuzzle.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The 3 x 3 sliding puzzle of v1 {@code SlidingPuzzle}: tiles 1 to 9, tile 9 being the empty square ("king", shown
 * with its own picture). Cells are numbered 0 to 8, row by row; tile {@code n} belongs in cell {@code n - 1}.
 */
public final class PuzzleBoard {

    /** The tile that marks the empty square. */
    public static final int EMPTY = 9;
    public static final int SIZE = 3;

    /** Cell of each tile, indexed by tile - 1. */
    private final int[] cells = new int[SIZE * SIZE];

    private PuzzleBoard() {
    }

    /**
     * v1 {@code createCards}: the empty square takes a random cell, then tiles 1 to 8 each take a random remaining
     * cell. As in v1, half of the deals cannot be solved.
     */
    public static PuzzleBoard deal(RandomGenerator random) {
        PuzzleBoard board = new PuzzleBoard();
        List<Integer> free = new ArrayList<>();
        for (int cell = 0; cell < SIZE * SIZE; cell++) {
            free.add(cell);
        }
        board.cells[EMPTY - 1] = free.remove(/* index */ random.nextInt(free.size()));
        for (int tile = 1; tile < EMPTY; tile++) {
            board.cells[tile - 1] = free.remove(/* index */ random.nextInt(free.size()));
        }
        return board;
    }

    /** A board with the given cell for each tile (index tile - 1), for tests. */
    public static PuzzleBoard of(int... cellOfTile) {
        PuzzleBoard board = new PuzzleBoard();
        System.arraycopy(cellOfTile, 0, board.cells, 0, board.cells.length);
        return board;
    }

    /** Cell (0 to 8) of {@code tile}. */
    public int cell(int tile) {
        return cells[tile - 1];
    }

    /** v1 {@code checkIfNeighbor}: the tile is next to the empty square, horizontally or vertically. */
    public boolean canMove(int tile) {
        if (tile == EMPTY) {
            return false;
        }
        int here = cell(tile);
        int empty = cell(EMPTY);
        int rows = Math.abs(here / SIZE - empty / SIZE);
        int columns = Math.abs(here % SIZE - empty % SIZE);
        return rows + columns == 1;
    }

    /** Slides {@code tile} into the empty square, which takes its place (v1 {@code fixCoord}). */
    public void move(int tile) {
        if (!canMove(tile)) {
            throw new IllegalArgumentException("Tile " + tile + " is not next to the empty square");
        }
        int here = cell(tile);
        cells[tile - 1] = cell(EMPTY);
        cells[EMPTY - 1] = here;
    }

    /** v1 {@code isGameOver}: every tile, the empty square included, is in its cell. */
    public boolean solved() {
        for (int tile = 1; tile <= EMPTY; tile++) {
            if (cell(tile) != tile - 1) {
                return false;
            }
        }
        return true;
    }
}
