package net.gazeplay.games.blocs.logic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * The grid of blocks covering the hidden picture (v1 {@code blocs.Blocs}): looking at a block removes it, or, with
 * the trail of ScratchCard, the blocks in a disc of {@value #TRAIL} blocks around it; the round is won once the
 * cleared share reaches the threshold. Rules, trail shape and win test are those of v1, including its float
 * arithmetic.
 */
public final class BlocGrid {

    /** v1 {@code trail}: radius of the scratched disc, in blocks. */
    public static final int TRAIL = 10;

    /** A block of the grid. */
    public record Cell(int column, int line) {
    }

    private final int columns;
    private final int lines;
    private final float percentsForWin;
    private final boolean trail;
    private final int initCount;
    private final boolean[][] present;
    private int remaining;
    private boolean finished;

    /** A full grid following {@code rules} (size, win threshold, trail). */
    public BlocGrid(BlocsRules rules) {
        this.columns = rules.columns();
        this.lines = rules.lines();
        this.percentsForWin = rules.percentsForWin();
        this.trail = rules.trail();
        this.initCount = columns * lines;
        this.present = new boolean[columns][lines];
        reset();
    }

    /** Covers the whole picture again (start of a round). */
    public void reset() {
        for (boolean[] column : present) {
            Arrays.fill(column, true);
        }
        remaining = initCount;
        finished = false;
    }

    public int columns() {
        return columns;
    }

    public int lines() {
        return lines;
    }

    public int remaining() {
        return remaining;
    }

    public boolean isPresent(int column, int line) {
        return column >= 0 && line >= 0 && column < columns && line < lines && present[column][line];
    }

    public boolean finished() {
        return finished;
    }

    /**
     * The gaze entered block ({@code column}, {@code line}): removes it (v1 {@code useTrail = false}) or the blocks
     * of the v1 trail around it (offsets from {@code -TRAIL} included to {@code TRAIL} excluded, within a distance
     * of {@code TRAIL}).
     *
     * @return the blocks removed, in v1 order
     */
    public List<Cell> look(int column, int line) {
        List<Cell> removed = new ArrayList<>();
        if (!trail) {
            remove(column, line, removed);
            return removed;
        }
        for (int i = -TRAIL; i < TRAIL; i++) {
            for (int j = -TRAIL; j < TRAIL; j++) {
                if (Math.sqrt(i * i + j * j) <= TRAIL) {
                    remove(column + i, line + j, removed);
                }
            }
        }
        return removed;
    }

    private void remove(int x, int y, List<Cell> removed) {
        if (isPresent(x, y)) {
            present[x][y] = false;
            remaining--;
            removed.add(new Cell(x, y));
        }
    }

    /**
     * v1 win test, made after each block entered: true once, when the cleared share first reaches the threshold
     * (the round is then finished).
     */
    public boolean checkWin() {
        if (((float) initCount - remaining) / initCount >= percentsForWin && !finished) {
            finished = true;
            return true;
        }
        return false;
    }

    /** Removes every remaining block (v1 {@code removeAllBlocs}, at the end of a round). */
    public List<Cell> clearAll() {
        List<Cell> removed = new ArrayList<>();
        for (int x = 0; x < columns; x++) {
            for (int y = 0; y < lines; y++) {
                remove(x, y, removed);
            }
        }
        return removed;
    }

    /**
     * The block seen at ({@code x}, {@code y}), as JavaFX picks it in v1: block (c, l) spans
     * {@code [c * width, c * width + width + 1)} (one extra pixel to avoid seams), later blocks (higher column,
     * then higher line) are drawn above earlier ones, and removed blocks are no longer hit.
     *
     * @return the topmost remaining block containing the point, if any
     */
    public Optional<Cell> cellAt(double x, double y, double cellWidth, double cellHeight) {
        if (!(cellWidth > 0) || !(cellHeight > 0) || x < 0 || y < 0) {
            return Optional.empty();
        }
        int lastColumn = Math.min(columns - 1, (int) Math.floor(x / cellWidth));
        int lastLine = Math.min(lines - 1, (int) Math.floor(y / cellHeight));
        int firstColumn = Math.max(0, (int) Math.floor((x - cellWidth - 1) / cellWidth));
        int firstLine = Math.max(0, (int) Math.floor((y - cellHeight - 1) / cellHeight));
        for (int c = lastColumn; c >= firstColumn; c--) {
            for (int l = lastLine; l >= firstLine; l--) {
                if (present[c][l] && x < c * cellWidth + cellWidth + 1 && y < l * cellHeight + cellHeight + 1) {
                    return Optional.of(new Cell(c, l));
                }
            }
        }
        return Optional.empty();
    }
}
