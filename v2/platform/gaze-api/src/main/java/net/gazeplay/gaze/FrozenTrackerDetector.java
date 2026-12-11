package net.gazeplay.gaze;

import java.time.Duration;

/**
 * Detects a tracker that keeps reporting the exact same position.
 * <p>
 * The legacy Tobii JNI bridge swallows every error and returns the screen centre ({@code 0.5, 0.5}) instead.
 * A real eye never produces bit-identical positions for seconds, so a constant stream of valid samples is
 * reported as frozen (GAZE-COMPAT invariant 6). Not thread-safe: feed it from a single thread.
 */
public final class FrozenTrackerDetector {

    private final long thresholdNanos;
    private GazeSample firstOfRun;
    private boolean frozen;

    public FrozenTrackerDetector(Duration threshold) {
        if (threshold.isNegative() || threshold.isZero()) {
            throw new IllegalArgumentException("threshold must be positive: " + threshold);
        }
        this.thresholdNanos = threshold.toNanos();
    }

    /**
     * Updates the detector.
     *
     * @return {@code true} while the tracker is considered frozen
     */
    public boolean update(GazeSample sample) {
        if (!sample.valid()) {
            // Invalid samples prove the device is reporting its real state: not frozen.
            firstOfRun = null;
            frozen = false;
            return false;
        }
        if (firstOfRun == null
            || Double.compare(firstOfRun.screenX(), sample.screenX()) != 0
            || Double.compare(firstOfRun.screenY(), sample.screenY()) != 0) {
            firstOfRun = sample;
            frozen = false;
            return false;
        }
        frozen = sample.timestampNanos() - firstOfRun.timestampNanos() >= thresholdNanos;
        return frozen;
    }

    public boolean isFrozen() {
        return frozen;
    }
}
