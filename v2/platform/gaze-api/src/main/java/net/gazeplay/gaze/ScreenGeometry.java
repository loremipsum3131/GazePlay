package net.gazeplay.gaze;

/**
 * Position and size, in virtual desktop pixels, of the screen a gaze device reports on.
 * <p>
 * Eye trackers such as Tobii report a position as ratios of the screen (0..1). It must be converted
 * with the geometry of the screen <em>currently showing the GazePlay window</em>, including its offset
 * on a multi-screen desktop (GAZE-COMPAT invariant 1).
 */
public record ScreenGeometry(double minX, double minY, double width, double height) {

    public ScreenGeometry {
        if (!(width > 0) || !(height > 0)) {
            throw new IllegalArgumentException("Screen size must be positive: " + width + "x" + height);
        }
        if (!Double.isFinite(minX) || !Double.isFinite(minY)) {
            throw new IllegalArgumentException("Screen origin must be finite: " + minX + ", " + minY);
        }
    }

    /** Horizontal screen position for a ratio (0 = left edge, 1 = right edge). */
    public double xFromRatio(double ratio) {
        return minX + ratio * width;
    }

    /** Vertical screen position for a ratio (0 = top edge, 1 = bottom edge). */
    public double yFromRatio(double ratio) {
        return minY + ratio * height;
    }

    /** Builds a valid sample from device ratios. */
    public GazeSample sampleFromRatios(double xRatio, double yRatio, long timestampNanos, String sourceId) {
        return GazeSample.at(xFromRatio(xRatio), yFromRatio(yRatio), timestampNanos, sourceId);
    }
}
