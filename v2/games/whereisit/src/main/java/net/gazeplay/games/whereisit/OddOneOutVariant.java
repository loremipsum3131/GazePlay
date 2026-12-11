package net.gazeplay.games.whereisit;

import net.gazeplay.games.whereisit.logic.GameType;

/** Variants of v1 {@code FindTheOddOneOutGameVariantGenerator}, in the same order. Labels: {@code variant.<NAME>}. */
public enum OddOneOutVariant implements WhereIsItVariant {
    GRID_2X2(2, 2, GameType.FIND_ODD),
    GRID_2X3(2, 3, GameType.FIND_ODD),
    GRID_3X2(3, 2, GameType.FIND_ODD),
    GRID_3X3(3, 3, GameType.FIND_ODD);

    private final int rows;
    private final int columns;
    private final GameType type;

    OddOneOutVariant(int rows, int columns, GameType type) {
        this.rows = rows;
        this.columns = columns;
        this.type = type;
    }

    @Override
    public int rows() {
        return rows;
    }

    @Override
    public int columns() {
        return columns;
    }

    @Override
    public GameType type() {
        return type;
    }
}
