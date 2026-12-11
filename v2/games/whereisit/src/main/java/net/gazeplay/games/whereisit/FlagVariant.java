package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.GroupedVariant;
import net.gazeplay.games.whereisit.logic.GameType;

/** Variants of v1 {@code WhereIsTheFlagGameVariantGenerator}, in the same order. Labels: {@code variant.<NAME>}. */
public enum FlagVariant implements WhereIsItVariant, GroupedVariant {
    MOST_FAMOUS_1X2(1, 2, GameType.FLAGS_MOST_FAMOUS),
    MOST_FAMOUS_2X2(2, 2, GameType.FLAGS_MOST_FAMOUS),
    MOST_FAMOUS_2X3(2, 3, GameType.FLAGS_MOST_FAMOUS),
    MOST_FAMOUS_3X2(3, 2, GameType.FLAGS_MOST_FAMOUS),
    MOST_FAMOUS_3X3(3, 3, GameType.FLAGS_MOST_FAMOUS),
    AFRICA_1X2(1, 2, GameType.FLAGS_AFRICA),
    AFRICA_2X2(2, 2, GameType.FLAGS_AFRICA),
    AFRICA_2X3(2, 3, GameType.FLAGS_AFRICA),
    AFRICA_3X2(3, 2, GameType.FLAGS_AFRICA),
    AFRICA_3X3(3, 3, GameType.FLAGS_AFRICA),
    AMERICA_1X2(1, 2, GameType.FLAGS_AMERICA),
    AMERICA_2X2(2, 2, GameType.FLAGS_AMERICA),
    AMERICA_2X3(2, 3, GameType.FLAGS_AMERICA),
    AMERICA_3X2(3, 2, GameType.FLAGS_AMERICA),
    AMERICA_3X3(3, 3, GameType.FLAGS_AMERICA),
    ASIA_1X2(1, 2, GameType.FLAGS_ASIA),
    ASIA_2X2(2, 2, GameType.FLAGS_ASIA),
    ASIA_2X3(2, 3, GameType.FLAGS_ASIA),
    ASIA_3X2(3, 2, GameType.FLAGS_ASIA),
    ASIA_3X3(3, 3, GameType.FLAGS_ASIA),
    EUROPE_1X2(1, 2, GameType.FLAGS_EUROPE),
    EUROPE_2X2(2, 2, GameType.FLAGS_EUROPE),
    EUROPE_2X3(2, 3, GameType.FLAGS_EUROPE),
    EUROPE_3X2(3, 2, GameType.FLAGS_EUROPE),
    EUROPE_3X3(3, 3, GameType.FLAGS_EUROPE),
    ALL_FLAGS_1X2(1, 2, GameType.FLAGS_ALL),
    ALL_FLAGS_2X2(2, 2, GameType.FLAGS_ALL),
    ALL_FLAGS_2X3(2, 3, GameType.FLAGS_ALL),
    ALL_FLAGS_3X2(3, 2, GameType.FLAGS_ALL),
    ALL_FLAGS_3X3(3, 3, GameType.FLAGS_ALL);

    private final int rows;
    private final int columns;
    private final GameType type;

    FlagVariant(int rows, int columns, GameType type) {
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
