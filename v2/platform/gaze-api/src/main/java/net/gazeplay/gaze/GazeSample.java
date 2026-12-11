package net.gazeplay.gaze;

import java.util.Objects;

/**
 * One gaze position reported by a {@link GazeSource}.
 *
 * @param screenX        horizontal position in screen pixels (virtual desktop coordinates)
 * @param screenY        vertical position in screen pixels (virtual desktop coordinates)
 * @param timestampNanos monotonic timestamp ({@link System#nanoTime()} time base)
 * @param valid          {@code false} when the device could not compute a position (blink, user absent);
 *                       the coordinates of an invalid sample must be ignored
 * @param sourceId       identifier of the source that produced the sample (for example {@code "tobii"})
 */
public record GazeSample(double screenX, double screenY, long timestampNanos, boolean valid, String sourceId) {

    public GazeSample {
        Objects.requireNonNull(sourceId, "sourceId");
        if (valid && (!Double.isFinite(screenX) || !Double.isFinite(screenY))) {
            throw new IllegalArgumentException("A valid sample needs finite coordinates: " + screenX + ", " + screenY);
        }
    }

    /** Creates a valid sample. */
    public static GazeSample at(double screenX, double screenY, long timestampNanos, String sourceId) {
        return new GazeSample(screenX, screenY, timestampNanos, true, sourceId);
    }

    /** Creates an invalid sample (no usable position). */
    public static GazeSample invalid(long timestampNanos, String sourceId) {
        return new GazeSample(Double.NaN, Double.NaN, timestampNanos, false, sourceId);
    }
}
