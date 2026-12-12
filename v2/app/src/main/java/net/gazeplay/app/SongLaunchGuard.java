package net.gazeplay.app;

import java.time.Duration;

/**
 * One video per decision (ADR-0017): a second selection within {@link #MINIMUM_INTERVAL} of the first (a fixation
 * and the click of a gaze-driving program, a double press, a tile selected again as the screen changes) opens
 * nothing. A browser takes a few seconds to come up: the first selection is enough.
 */
final class SongLaunchGuard {

    static final Duration MINIMUM_INTERVAL = Duration.ofSeconds(3);

    private long launchedAt = Long.MIN_VALUE;

    /** A video is chosen at {@code now} (nanoseconds): whether it may be opened. */
    boolean tryLaunch(long now) {
        if (launchedAt != Long.MIN_VALUE && now - launchedAt < MINIMUM_INTERVAL.toNanos()) {
            return false;
        }
        launchedAt = now;
        return true;
    }

    /** The last launch failed (no browser): the next choice may open at once. */
    void reset() {
        launchedAt = Long.MIN_VALUE;
    }
}
