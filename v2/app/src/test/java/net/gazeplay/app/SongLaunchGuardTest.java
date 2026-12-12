package net.gazeplay.app;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** One video per decision: a second selection soon after the first opens nothing. */
class SongLaunchGuardTest {

    private static final long SECOND = 1_000_000_000L;

    @Test
    void aSecondLaunchWithinTheIntervalIsRefused() {
        SongLaunchGuard guard = new SongLaunchGuard();
        long start = -5 * SECOND; // nanoTime may be negative
        assertThat(guard.tryLaunch(start)).isTrue();
        assertThat(guard.tryLaunch(start + 1)).isFalse();
        assertThat(guard.tryLaunch(start + 2 * SECOND)).isFalse();
        assertThat(guard.tryLaunch(start + SongLaunchGuard.MINIMUM_INTERVAL.toNanos())).isTrue();
        assertThat(guard.tryLaunch(start + SongLaunchGuard.MINIMUM_INTERVAL.toNanos() + SECOND)).isFalse();
    }
}
