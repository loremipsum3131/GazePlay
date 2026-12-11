package net.gazeplay.gaze;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Turns gaze samples into {@link GazeEventType#ENTERED} / {@link GazeEventType#MOVED} /
 * {@link GazeEventType#EXITED} events for registered targets.
 * <p>
 * Rules (GAZE-COMPAT §2):
 * <ul>
 *   <li>only active targets receive events; a target that becomes inactive while looked at receives
 *       {@code EXITED} on the next sample;</li>
 *   <li>unregistering a target that is looked at sends it {@code EXITED};</li>
 *   <li>short runs of invalid samples (blinks) are ignored; when only invalid samples arrive for longer
 *       than the grace period (user absent, tracker lost), every looked-at target receives {@code EXITED}
 *       so that no fixation can complete without a gaze.</li>
 * </ul>
 * Not thread-safe: drive it from a single thread (the UI thread, once per frame). Listeners may register
 * or unregister targets while being notified.
 */
public final class GazeDispatcher {

    /** Default tolerance for invalid samples, long enough for a blink. */
    public static final Duration DEFAULT_INVALID_GRACE = Duration.ofMillis(300);

    private final long invalidGraceNanos;
    private final Map<Registration, TargetState> targets = new LinkedHashMap<>();
    private long lastValidNanos = Long.MIN_VALUE;

    public GazeDispatcher() {
        this(DEFAULT_INVALID_GRACE);
    }

    public GazeDispatcher(Duration invalidGrace) {
        if (invalidGrace.isNegative()) {
            throw new IllegalArgumentException("invalidGrace must not be negative: " + invalidGrace);
        }
        this.invalidGraceNanos = invalidGrace.toNanos();
    }

    /**
     * Registers a target. The returned registration must be closed when the target goes away
     * (the game scope does it automatically).
     */
    public Registration register(GazeTarget target, GazeListener listener) {
        Registration registration = new Registration(Objects.requireNonNull(target, "target"),
            Objects.requireNonNull(listener, "listener"));
        targets.put(registration, new TargetState());
        return registration;
    }

    /** Number of currently registered targets (for leak checks in tests). */
    public int registeredCount() {
        return targets.size();
    }

    /** Processes one sample. */
    public void dispatch(GazeSample sample) {
        if (!sample.valid()) {
            if (lastValidNanos != Long.MIN_VALUE && sample.timestampNanos() - lastValidNanos > invalidGraceNanos) {
                exitAll();
            }
            return;
        }
        lastValidNanos = sample.timestampNanos();
        for (Registration registration : snapshot()) {
            TargetState state = targets.get(registration);
            if (state == null) {
                continue; // unregistered by a listener during this dispatch
            }
            boolean inside = registration.target.isActive()
                && registration.target.contains(sample.screenX(), sample.screenY());
            if (inside) {
                GazeEventType type = state.inside ? GazeEventType.MOVED : GazeEventType.ENTERED;
                state.inside = true;
                state.lastSample = sample;
                registration.listener.onGaze(type, sample);
            } else if (state.inside) {
                state.inside = false;
                state.lastSample = sample;
                registration.listener.onGaze(GazeEventType.EXITED, sample);
            }
        }
    }

    /** Sends {@code EXITED} to every looked-at target, for example when the gaze source changes. */
    public void exitAll() {
        for (Registration registration : snapshot()) {
            TargetState state = targets.get(registration);
            if (state != null && state.inside) {
                state.inside = false;
                registration.listener.onGaze(GazeEventType.EXITED, state.lastSample);
            }
        }
    }

    private List<Registration> snapshot() {
        return new ArrayList<>(targets.keySet());
    }

    private static final class TargetState {
        private boolean inside;
        private GazeSample lastSample;
    }

    /** Handle returned by {@link #register}; closing it unregisters the target. Idempotent. */
    public final class Registration implements AutoCloseable {

        private final GazeTarget target;
        private final GazeListener listener;

        private Registration(GazeTarget target, GazeListener listener) {
            this.target = target;
            this.listener = listener;
        }

        @Override
        public void close() {
            TargetState state = targets.remove(this);
            if (state != null && state.inside) {
                listener.onGaze(GazeEventType.EXITED, state.lastSample);
            }
        }
    }
}
