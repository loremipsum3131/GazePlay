package net.gazeplay.games.ninja.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PaceTest {

    /** Plays a round lasting {@code duration} ms from {@code start}; returns the end time. */
    private static long round(Pace pace, long start, long duration) {
        pace.roundStarted(start);
        pace.hit(start + duration);
        return start + duration;
    }

    @Test
    void startsAtThreeSeconds() {
        Pace pace = new Pace();

        assertThat(pace.adaptLength()).isEqualTo(Pace.INITIAL_LENGTH_MS);
    }

    @Test
    void hitTooSoonAfterTheRoundStartDoesNotCount() {
        Pace pace = new Pace();
        pace.roundStarted(1000);

        assertThat(pace.hit(1099)).isFalse();
        assertThat(pace.hit(1199)).isTrue();
    }

    @Test
    void threeQuickHitsMakeItFaster() {
        Pace pace = new Pace();
        long time = 0;
        for (int i = 0; i < 3; i++) {
            time = round(pace, time, 800);
        }

        assertThat(pace.adaptLength()).isEqualTo(2600);
        // v1: applied again at every move until a new hit changes the count.
        assertThat(pace.adaptLength()).isEqualTo(2200);
    }

    @Test
    void threeSlowHitsMakeItSlower() {
        Pace pace = new Pace();
        long time = 0;
        for (int i = 0; i < 3; i++) {
            time = round(pace, time, 2000);
        }

        assertThat(pace.adaptLength()).isEqualTo(3400);
    }

    @Test
    void mixedHitsOrIncompleteWindowsChangeNothing() {
        Pace pace = new Pace();
        long time = round(pace, 0, 800);
        time = round(pace, time, 800);
        assertThat(pace.adaptLength()).isEqualTo(3000);

        round(pace, time, 1500);
        assertThat(pace.adaptLength()).isEqualTo(3000);
    }

    @Test
    void uncountedHitsAreNotInTheWindow() {
        Pace pace = new Pace();
        long time = round(pace, 0, 800);
        time = round(pace, time, 800);
        time = round(pace, time, 50);
        assertThat(pace.adaptLength()).isEqualTo(3000);

        round(pace, time, 800);
        assertThat(pace.adaptLength()).isEqualTo(2600);
    }

    @Test
    void lengthStaysBetweenTheV1Bounds() {
        Pace fast = new Pace();
        Pace slow = new Pace();
        long time = 0;
        for (int i = 0; i < 3; i++) {
            time = round(fast, time, 500);
            round(slow, time, 5000);
        }
        for (int i = 0; i < 50; i++) {
            fast.adaptLength();
            slow.adaptLength();
        }

        assertThat(fast.length()).isEqualTo(600);
        assertThat(slow.length()).isEqualTo(11_800);
    }
}
