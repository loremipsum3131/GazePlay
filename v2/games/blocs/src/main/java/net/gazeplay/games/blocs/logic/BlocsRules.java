package net.gazeplay.games.blocs.logic;

/**
 * The settings of v1 {@code blocs.Blocs}, shared by Blocks and ScratchCard: the v1 constructor parameters.
 *
 * @param columns        number of columns (v1 {@code nbColumns})
 * @param lines          number of lines (v1 {@code nbLines})
 * @param colors         blocks of random colours (true) or of the background colour (false)
 * @param percentsForWin cleared share that wins the round (v1 "percents 4 win")
 * @param trail          looking at a block removes a disc of blocks around it (true) or this block only (false)
 */
public record BlocsRules(int columns, int lines, boolean colors, float percentsForWin, boolean trail) {

    /** v1 {@code ScratchCardGameLauncher}: {@code Blocs(100, 100, false, 0.6f, true)}. */
    public static final BlocsRules SCRATCH_CARD = new BlocsRules(100, 100, false, 0.6f, true);

    public BlocsRules {
        if (columns <= 0 || lines <= 0) {
            throw new IllegalArgumentException("Empty grid: " + columns + " x " + lines);
        }
    }

    /**
     * v1 {@code BlocsGameLauncher}: {@code Blocs(width, height, true, 1, false)} for a {@code size} x {@code size}
     * variant (lines = width, columns = height).
     */
    public static BlocsRules blocks(int size) {
        return new BlocsRules(size, size, true, 1, false);
    }
}
