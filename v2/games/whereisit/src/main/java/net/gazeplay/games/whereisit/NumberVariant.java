package net.gazeplay.games.whereisit;

import net.gazeplay.games.whereisit.logic.GameType;

/** Variants of v1 {@code WhereIsItGameVariantGenerator}, in the same order. Labels: {@code variant.<NAME>}. */
public enum NumberVariant implements WhereIsItVariant {
    GRID_1X2(1, 2, GameType.NUMBERS),
    GRID_2X2(2, 2, GameType.NUMBERS),
    GRID_2X3(2, 3, GameType.NUMBERS),
    GRID_3X2(3, 2, GameType.NUMBERS),
    GRID_3X3(3, 3, GameType.NUMBERS);

    private final int rows;
    private final int columns;
    private final GameType type;

    NumberVariant(int rows, int columns, GameType type) {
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
