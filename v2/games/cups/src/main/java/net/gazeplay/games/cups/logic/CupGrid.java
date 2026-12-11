package net.gazeplay.games.cups.logic;

/**
 * Cells of the cups during a round (v1 {@code PositionCup.cellX/cellY}). Cup {@code i} starts in column
 * {@code i} of the middle row.
 */
public final class CupGrid {

    private final int[] columns;
    private final int[] rows;

    public CupGrid(int cups) {
        columns = new int[cups];
        rows = new int[cups];
        for (int cup = 0; cup < cups; cup++) {
            columns[cup] = cup;
            rows[cup] = cups / 2;
        }
    }

    public int cups() {
        return columns.length;
    }

    public int column(int cup) {
        return columns[cup];
    }

    public int row(int cup) {
        return rows[cup];
    }

    /** The cup in the given cell, or -1. */
    public int cupAt(int column, int row) {
        for (int cup = 0; cup < columns.length; cup++) {
            if (columns[cup] == column && rows[cup] == row) {
                return cup;
            }
        }
        return -1;
    }

    /**
     * Moves the cup standing in the source cell of {@code move} to its target cell.
     *
     * @return the cup moved
     * @throws IllegalStateException if no cup stands in the source cell (as v1)
     */
    public int apply(Move move) {
        int cup = cupAt(move.fromX(), move.fromY());
        if (cup < 0) {
            throw new IllegalStateException("The cup positions haven't been set up properly: " + move);
        }
        columns[cup] = move.toX();
        rows[cup] = move.toY();
        return cup;
    }
}
