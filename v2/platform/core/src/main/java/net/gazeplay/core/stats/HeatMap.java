package net.gazeplay.core.stats;

import java.util.Objects;
import java.util.Set;

/**
 * Heat map of a game, computed when it is displayed (ADR-0011: no image is written): the positions of the
 * chosen channels are counted on a grid, smoothed with a separable Gaussian kernel, then scaled to 0..1.
 * Pure computation: run it off the JavaFX thread.
 */
public final class HeatMap {

    /** Largest grid accepted (a 400 x 400 grid is already finer than the eye tracker). */
    public static final int MAX_CELLS = 400 * 400;

    private final int columns;
    private final int rows;
    /** {@code columns * rows} intensities from 0 to 1, row by row from the top left. */
    private final float[] values;

    private HeatMap(int columns, int rows, float[] values) {
        if (columns < 1 || rows < 1 || (long) columns * rows > MAX_CELLS) {
            throw new IllegalArgumentException("Invalid grid " + columns + " x " + rows);
        }
        Objects.requireNonNull(values, "values");
        if (values.length != columns * rows) {
            throw new IllegalArgumentException("values do not match the grid");
        }
        this.columns = columns;
        this.rows = rows;
        this.values = values;
    }

    /** Cells per row. */
    public int columns() {
        return columns;
    }

    public int rows() {
        return rows;
    }

    /** Intensity of a cell. */
    public float value(int column, int row) {
        Objects.checkIndex(column, columns);
        Objects.checkIndex(row, rows);
        return values[row * columns + column];
    }

    /**
     * Computes the heat map of the positions of {@code channels}.
     *
     * @param radius standard deviation of the smoothing, in cells (0: none)
     */
    public static HeatMap of(GazeTrace trace, Set<GazeChannel> channels, int columns, int rows, double radius) {
        if (columns < 1 || rows < 1 || (long) columns * rows > MAX_CELLS) {
            throw new IllegalArgumentException("Invalid grid " + columns + " x " + rows);
        }
        float[] counts = new float[columns * rows];
        for (int i = 0; i < trace.size(); i++) {
            if (channels.contains(trace.channel(i))) {
                int column = (int) Math.min(columns - 1, Math.floor(trace.x(i) * columns));
                int row = (int) Math.min(rows - 1, Math.floor(trace.y(i) * rows));
                counts[row * columns + column]++;
            }
        }
        float[] smoothed = radius > 0 ? blur(counts, columns, rows, radius) : counts;
        float max = 0;
        for (float value : smoothed) {
            max = Math.max(max, value);
        }
        if (max > 0) {
            for (int i = 0; i < smoothed.length; i++) {
                smoothed[i] /= max;
            }
        }
        return new HeatMap(columns, rows, smoothed);
    }

    private static float[] blur(float[] values, int columns, int rows, double sigma) {
        int reach = (int) Math.ceil(3 * sigma);
        float[] kernel = new float[2 * reach + 1];
        for (int k = -reach; k <= reach; k++) {
            kernel[k + reach] = (float) Math.exp(-(k * k) / (2 * sigma * sigma));
        }
        float[] horizontal = new float[values.length];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                float sum = 0;
                for (int k = -reach; k <= reach; k++) {
                    int c = column + k;
                    if (c >= 0 && c < columns) {
                        sum += values[row * columns + c] * kernel[k + reach];
                    }
                }
                horizontal[row * columns + column] = sum;
            }
        }
        float[] result = new float[values.length];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                float sum = 0;
                for (int k = -reach; k <= reach; k++) {
                    int r = row + k;
                    if (r >= 0 && r < rows) {
                        sum += horizontal[r * columns + column] * kernel[k + reach];
                    }
                }
                result[row * columns + column] = sum;
            }
        }
        return result;
    }
}
