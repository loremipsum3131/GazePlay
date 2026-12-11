package net.gazeplay.gaze;

import java.time.Duration;
import java.util.Objects;

/**
 * Fires an action once the gaze has stayed continuously on a target for the fixation length
 * (the user's {@code FIXATIONLENGTH} setting, GAZE-COMPAT invariant 3).
 * <p>
 * Feed it the target's gaze events ({@link #onGaze}) and call {@link #tick(long)} every frame so that
 * the fixation completes even when the eye is perfectly still and the source sends no new sample.
 * Not thread-safe: use it on the thread that drives the {@link GazeDispatcher}.
 */
public final class DwellDetector implements GazeListener {

    private final long fixationNanos;
    private final boolean repeat;
    private final Runnable action;

    private boolean inside;
    private boolean fired;
    private long enteredAtNanos;

    /**
     * @param fixation duration the gaze must stay on the target
     * @param repeat   {@code false}: fire once per visit; {@code true}: fire again after each further fixation
     *                 length while the gaze stays on the target
     * @param action   what to do when the fixation completes
     */
    public DwellDetector(Duration fixation, boolean repeat, Runnable action) {
        if (fixation.isNegative() || fixation.isZero()) {
            throw new IllegalArgumentException("fixation must be positive: " + fixation);
        }
        this.fixationNanos = fixation.toNanos();
        this.repeat = repeat;
        this.action = Objects.requireNonNull(action, "action");
    }

    @Override
    public void onGaze(GazeEventType type, GazeSample sample) {
        switch (type) {
            case ENTERED -> {
                inside = true;
                fired = false;
                enteredAtNanos = sample.timestampNanos();
            }
            case MOVED -> tick(sample.timestampNanos());
            case EXITED -> {
                inside = false;
                fired = false;
            }
        }
    }

    /** Advances time; fires the action when the fixation length is reached. */
    public void tick(long nowNanos) {
        if (!inside || (fired && !repeat)) {
            return;
        }
        if (nowNanos - enteredAtNanos >= fixationNanos) {
            fired = true;
            if (repeat) {
                enteredAtNanos = nowNanos;
            }
            action.run();
        }
    }

    /** Progress of the current fixation, from 0 to 1, for gauges. */
    public double progress(long nowNanos) {
        if (!inside) {
            return 0;
        }
        if (fired && !repeat) {
            return 1;
        }
        return Math.min(1.0, Math.max(0.0, (double) (nowNanos - enteredAtNanos) / fixationNanos));
    }

    public boolean isGazed() {
        return inside;
    }
}
