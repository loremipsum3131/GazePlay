package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.GroupedVariant;
import net.gazeplay.games.whereisit.logic.GameType;

/** Variants of v1 {@code WhereIsTheLetterGameVariantGenerator}, in the same order. Labels: {@code variant.<NAME>}. */
public enum LetterVariant implements WhereIsItVariant, GroupedVariant {
    VOWELS_1X2(1, 2, GameType.LETTERS_VOWELS),
    VOWELS_2X2(2, 2, GameType.LETTERS_VOWELS),
    VOWELS_2X3(2, 3, GameType.LETTERS_VOWELS),
    VOWELS_3X2(3, 2, GameType.LETTERS_VOWELS),
    CONSONANTS_1X2(1, 2, GameType.LETTERS_CONSONANTS),
    CONSONANTS_2X2(2, 2, GameType.LETTERS_CONSONANTS),
    CONSONANTS_2X3(2, 3, GameType.LETTERS_CONSONANTS),
    CONSONANTS_3X2(3, 2, GameType.LETTERS_CONSONANTS),
    CONSONANTS_3X3(3, 3, GameType.LETTERS_CONSONANTS),
    ALL_LETTERS_1X2(1, 2, GameType.LETTERS_ALL),
    ALL_LETTERS_2X2(2, 2, GameType.LETTERS_ALL),
    ALL_LETTERS_2X3(2, 3, GameType.LETTERS_ALL),
    ALL_LETTERS_3X2(3, 2, GameType.LETTERS_ALL),
    ALL_LETTERS_3X3(3, 3, GameType.LETTERS_ALL);

    private final int rows;
    private final int columns;
    private final GameType type;

    LetterVariant(int rows, int columns, GameType type) {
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
