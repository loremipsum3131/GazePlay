package net.gazeplay.games.whereisit;

import net.gazeplay.games.whereisit.logic.GameType;

/**
 * A variant of a WhereIsIt game: the grid of cards and the kind of round (v1 {@code DimensionGameVariant} or
 * {@code DimensionDifficultyGameVariant}, mapped to a {@code WhereIsItGameType} by the v1 launcher). Implemented
 * by the variant enums, whose constants keep the v1 order; labels: {@code variant.<NAME>} ("2x3 Farm").
 */
public interface WhereIsItVariant {

    /** Number of rows (v1 "width", the first number of the label). */
    int rows();

    /** Number of columns (v1 "height", the second number of the label). */
    int columns();

    GameType type();

    /**
     * Group of a variant named {@code <GROUP>_<rows>X<columns>} ({@code FARM_2X3}, {@code ALL_ANIMALS_1X2}): its name
     * without the grid size, the v1 tab of the variant dialog.
     */
    static String groupOf(Enum<?> variant) {
        String name = variant.name();
        return name.substring(0, name.lastIndexOf('_'));
    }
}
