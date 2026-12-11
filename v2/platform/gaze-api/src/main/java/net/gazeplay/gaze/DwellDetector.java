package net.gazeplay.gaze;

import java.time.Duration;
import java.util.Objects;

/**
 * Fires an action once the gaze has stayed continuously on a target for an optional start delay plus
 * the fixation length (the user's {@code FIXATION_LENGTH} setting, GAZE-COMPAT invariant 3).
 * <p>
 * v1 timings to reproduce when porting: {@code ProgressButton.assignIndicatorUpdatable} and
 * {@code ProgressPortrait.assignIndicator} wait {@link #V1_BUTTON_START_DELAY} before counting the fixation;
 * {@code ProgressPortrait.assignIndicatorUpdatable} and {@code GazeIndicator} have no start delay.
 * <p>
 * Feed it the target's gaze events ({@link #onGaze}) and call {@link #tick(long)} every frame so that
 * the fixation completes even when the eye is perfectly still and the source sends no new sample.
 * Not thread-safe: use it on the thread that drives the {@link GazeDispatcher}.
 */
public final class DwellDetector implements GazeListener {

    /**
     * Start delay ({@code setDelay(300)}) of the v1 {@code ProgressButton.assignIndicatorUpdatable} and
     * {@code ProgressPortrait.assignIndicator} (not of {@code ProgressPortrait.assignIndicatorUpdatable}).
     */
    public static final Duration V1_BUTTON_START_DELAY = Duration.ofMillis(300);

    private final long startDelayNanos;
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
        this(Duration.ZERO, fixation, repeat, action);
    }

    /**
     * Creates a detector whose fixation only starts being counted after a delay on the target.
     *
     * @param startDelay time on the target before the fixation starts being counted (no progress meanwhile)
     * @param fixation   duration the gaze must stay on the target once the delay has elapsed
     * @param repeat     {@code false}: fire once per visit; {@code true}: fire again after each further fixation
     *                   length while the gaze stays on the target
     * @param action     what to do when the fixation completes
     */
    public DwellDetector(Duration startDelay, Duration fixation, boolean repeat, Runnable action) {
        if (startDelay.isNegative()) {
            throw new IllegalArgumentException("startDelay must not be negative: " + startDelay);
        }
        if (fixation.isNegative() || fixation.isZero()) {
            throw new IllegalArgumentException("fixation must be positive: " + fixation);
        }
        this.startDelayNanos = startDelay.toNanos();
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
        if (nowNanos - enteredAtNanos >= startDelayNanos + fixationNanos) {
            fired = true;
            if (repeat) {
                // The start delay applies to the first fixation of a visit only.
                enteredAtNanos = nowNanos - startDelayNanos;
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
        return Math.min(1.0, Math.max(0.0, (double) (nowNanos - enteredAtNanos - startDelayNanos) / fixationNanos));
    }

    public boolean isGazed() {
        return inside;
    }
}
