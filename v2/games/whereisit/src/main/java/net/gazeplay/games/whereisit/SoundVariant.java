package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.GroupedVariant;
import net.gazeplay.games.whereisit.logic.GameType;

/** Variants of v1 {@code WhereIsTheSoundGameVariantGenerator}, in the same order. Labels: {@code variant.<NAME>}. */
public enum SoundVariant implements WhereIsItVariant, GroupedVariant {
    ANIMALS_1X2(1, 2, GameType.SOUNDS_ANIMALS),
    ANIMALS_2X2(2, 2, GameType.SOUNDS_ANIMALS),
    ANIMALS_2X3(2, 3, GameType.SOUNDS_ANIMALS),
    ANIMALS_3X2(3, 2, GameType.SOUNDS_ANIMALS),
    ANIMALS_3X3(3, 3, GameType.SOUNDS_ANIMALS),
    INSTRUMENTS_1X2(1, 2, GameType.SOUNDS_INSTRUMENTS),
    INSTRUMENTS_2X2(2, 2, GameType.SOUNDS_INSTRUMENTS),
    INSTRUMENTS_2X3(2, 3, GameType.SOUNDS_INSTRUMENTS),
    INSTRUMENTS_3X2(3, 2, GameType.SOUNDS_INSTRUMENTS),
    INSTRUMENTS_3X3(3, 3, GameType.SOUNDS_INSTRUMENTS),
    ALL_SOUNDS_1X2(1, 2, GameType.SOUNDS_ALL),
    ALL_SOUNDS_2X2(2, 2, GameType.SOUNDS_ALL),
    ALL_SOUNDS_2X3(2, 3, GameType.SOUNDS_ALL),
    ALL_SOUNDS_3X2(3, 2, GameType.SOUNDS_ALL),
    ALL_SOUNDS_3X3(3, 3, GameType.SOUNDS_ALL);

    private final int rows;
    private final int columns;
    private final GameType type;

    SoundVariant(int rows, int columns, GameType type) {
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
