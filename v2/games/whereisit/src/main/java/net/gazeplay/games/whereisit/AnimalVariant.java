package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.GroupedVariant;
import net.gazeplay.games.whereisit.logic.GameType;

/** Variants of v1 {@code WhereIsTheAnimalGameVariantGenerator}, in the same order. Labels: {@code variant.<NAME>}. */
public enum AnimalVariant implements WhereIsItVariant, GroupedVariant {
    FARM_1X2(1, 2, GameType.ANIMALS_FARM),
    FARM_2X2(2, 2, GameType.ANIMALS_FARM),
    FARM_2X3(2, 3, GameType.ANIMALS_FARM),
    FARM_3X2(3, 2, GameType.ANIMALS_FARM),
    FARM_3X3(3, 3, GameType.ANIMALS_FARM),
    FOREST_1X2(1, 2, GameType.ANIMALS_FOREST),
    FOREST_2X2(2, 2, GameType.ANIMALS_FOREST),
    FOREST_2X3(2, 3, GameType.ANIMALS_FOREST),
    FOREST_3X2(3, 2, GameType.ANIMALS_FOREST),
    FOREST_3X3(3, 3, GameType.ANIMALS_FOREST),
    SAVANNA_1X2(1, 2, GameType.ANIMALS_SAVANNA),
    SAVANNA_2X2(2, 2, GameType.ANIMALS_SAVANNA),
    SAVANNA_2X3(2, 3, GameType.ANIMALS_SAVANNA),
    SAVANNA_3X2(3, 2, GameType.ANIMALS_SAVANNA),
    SAVANNA_3X3(3, 3, GameType.ANIMALS_SAVANNA),
    BIRDS_1X2(1, 2, GameType.ANIMALS_BIRDS),
    BIRDS_2X2(2, 2, GameType.ANIMALS_BIRDS),
    BIRDS_2X3(2, 3, GameType.ANIMALS_BIRDS),
    BIRDS_3X2(3, 2, GameType.ANIMALS_BIRDS),
    BIRDS_3X3(3, 3, GameType.ANIMALS_BIRDS),
    MARITIME_1X2(1, 2, GameType.ANIMALS_MARITIME),
    MARITIME_2X2(2, 2, GameType.ANIMALS_MARITIME),
    MARITIME_2X3(2, 3, GameType.ANIMALS_MARITIME),
    MARITIME_3X2(3, 2, GameType.ANIMALS_MARITIME),
    MARITIME_3X3(3, 3, GameType.ANIMALS_MARITIME),
    ALL_ANIMALS_1X2(1, 2, GameType.ANIMALS_ALL),
    ALL_ANIMALS_2X2(2, 2, GameType.ANIMALS_ALL),
    ALL_ANIMALS_2X3(2, 3, GameType.ANIMALS_ALL),
    ALL_ANIMALS_3X2(3, 2, GameType.ANIMALS_ALL),
    ALL_ANIMALS_3X3(3, 3, GameType.ANIMALS_ALL),
    DYNAMIC_1X2(1, 2, GameType.ANIMALS_DYNAMIC);

    private final int rows;
    private final int columns;
    private final GameType type;

    AnimalVariant(int rows, int columns, GameType type) {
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
