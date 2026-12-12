package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.GroupedVariant;
import net.gazeplay.sdk.UserFolderVariant;

/**
 * Variants of v1 {@code WhereIsItGameVariantGenerator}, in the same order: the grid of cards. Each grid is a group
 * (labels {@code group.<GROUP>}) whose tiles are the caregiver's folders: the sub-folders of
 * {@code <files directory>/whereisit/}, and first the folder of the v1 setting {@code WHERE_IS_IT_DIR} when it is set.
 */
public enum CustomVariant implements GroupedVariant, UserFolderVariant {
    GRID_1X2(1, 2),
    GRID_2X2(2, 2),
    GRID_2X3(2, 3),
    GRID_3X2(3, 2),
    GRID_3X3(3, 3);

    /** Folder of the caregiver's folders, in the user's files directory. */
    public static final String FOLDER = "whereisit";
    /** v1 setting: the one folder of v1 (an absolute path). */
    public static final String V1_SETTING = "WHERE_IS_IT_DIR";

    private final int rows;
    private final int columns;

    CustomVariant(int rows, int columns) {
        this.rows = rows;
        this.columns = columns;
    }

    /** Number of rows (v1 "width", the first number of the label). */
    public int rows() {
        return rows;
    }

    /** Number of columns (v1 "height", the second number of the label). */
    public int columns() {
        return columns;
    }

    @Override
    public String group() {
        return name().substring("GRID_".length());
    }

    @Override
    public String userFolder() {
        return FOLDER;
    }

    @Override
    public String legacyFolderSetting() {
        return V1_SETTING;
    }
}
