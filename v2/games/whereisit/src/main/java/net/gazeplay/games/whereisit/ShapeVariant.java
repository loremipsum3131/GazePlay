package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.GroupedVariant;
import net.gazeplay.games.whereisit.logic.GameType;

/** Variants of v1 {@code WhereIsTheShapeGameVariantGenerator}, in the same order. Labels: {@code variant.<NAME>}. */
public enum ShapeVariant implements WhereIsItVariant, GroupedVariant {
    EASY_1X2(1, 2, GameType.SHAPES_EASY),
    EASY_2X2(2, 2, GameType.SHAPES_EASY),
    EASY_2X3(2, 3, GameType.SHAPES_EASY),
    EASY_3X2(3, 2, GameType.SHAPES_EASY),
    NORMAL_1X2(1, 2, GameType.SHAPES_NORMAL),
    NORMAL_2X2(2, 2, GameType.SHAPES_NORMAL),
    NORMAL_2X3(2, 3, GameType.SHAPES_NORMAL),
    NORMAL_3X2(3, 2, GameType.SHAPES_NORMAL),
    NORMAL_3X3(3, 3, GameType.SHAPES_NORMAL),
    HARD_1X2(1, 2, GameType.SHAPES_HARD),
    HARD_2X2(2, 2, GameType.SHAPES_HARD),
    HARD_2X3(2, 3, GameType.SHAPES_HARD),
    HARD_3X2(3, 2, GameType.SHAPES_HARD),
    HARD_3X3(3, 3, GameType.SHAPES_HARD);

    private final int rows;
    private final int columns;
    private final GameType type;

    ShapeVariant(int rows, int columns, GameType type) {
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

    /** v1 tabs of the variant dialog: the name without the grid size. */
    @Override
    public String group() {
        return WhereIsItVariant.groupOf(this);
    }
}
