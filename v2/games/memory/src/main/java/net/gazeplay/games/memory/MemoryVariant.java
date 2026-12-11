package net.gazeplay.games.memory;

import net.gazeplay.sdk.GroupedVariant;
import net.gazeplay.games.memory.logic.Grid;

/**
 * Size of the grid (v1 {@code MemoryGameVariantGenerator}: {@code DimensionDifficultyGameVariant(lines, columns,
 * "Normal" | "Dynamic")}, labelled {@code "<lines>x<columns> <difficulty>"}, same order). Labels:
 * {@code variant.<NAME>}. {@link #DYNAMIC_2X2} starts with 2 x 2 cards and adapts the grid to the player.
 */
public enum MemoryVariant implements GroupedVariant {
    NORMAL_2X2(2, 2, false),
    NORMAL_2X3(2, 3, false),
    NORMAL_3X2(3, 2, false),
    NORMAL_3X4(3, 4, false),
    NORMAL_4X3(4, 3, false),
    DYNAMIC_2X2(2, 2, true);

    private final int lines;
    private final int columns;
    private final boolean dynamic;

    MemoryVariant(int lines, int columns, boolean dynamic) {
        this.lines = lines;
        this.columns = columns;
        this.dynamic = dynamic;
    }

    /** Grid of the first round. */
    public Grid grid() {
        return new Grid(lines, columns);
    }

    /** Whether the grid adapts to the player (v1 difficulty "Dynamic"). */
    public boolean dynamic() {
        return dynamic;
    }

    /** v1 tabs of the variant dialog: Static, Dynamic. */
    @Override
    public String group() {
        return dynamic ? "DYNAMIC" : "STATIC";
    }
}
