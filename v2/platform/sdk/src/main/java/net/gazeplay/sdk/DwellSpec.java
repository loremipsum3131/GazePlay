package net.gazeplay.sdk;

import java.time.Duration;
import java.util.Objects;

/**
 * How a fixation is detected.
 *
 * @param startDelay time on the node before the fixation is counted (v1 buttons: 300 ms)
 * @param fixation   fixation length once the delay has elapsed
 * @param repeat     {@code true} to fire again after each further fixation length while the gaze stays
 */
public record DwellSpec(Duration startDelay, Duration fixation, boolean repeat) {

    /**
     * Start delay of the v1 {@code ProgressButton.assignIndicatorUpdatable} and {@code ProgressPortrait.assignIndicator}
     * ({@code ProgressPortrait.assignIndicatorUpdatable} has none: {@link #of}).
     */
    public static final Duration V1_BUTTON_START_DELAY = Duration.ofMillis(300);

    public DwellSpec {
        Objects.requireNonNull(startDelay, "startDelay");
        Objects.requireNonNull(fixation, "fixation");
        if (startDelay.isNegative() || fixation.isNegative() || fixation.isZero()) {
            throw new IllegalArgumentException("Invalid dwell: delay " + startDelay + ", fixation " + fixation);
        }
    }

    /** Fixation without start delay, firing once per visit (v1 {@code GazeIndicator}). */
    public static DwellSpec of(Duration fixation) {
        return new DwellSpec(Duration.ZERO, fixation, false);
    }

    /** v1 button timing: 300 ms start delay, then {@code fixation}, once per visit. */
    public static DwellSpec button(Duration fixation) {
        return new DwellSpec(V1_BUTTON_START_DELAY, fixation, false);
    }
}
