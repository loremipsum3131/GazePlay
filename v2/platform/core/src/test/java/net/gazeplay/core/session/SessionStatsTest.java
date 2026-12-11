package net.gazeplay.core.session;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class SessionStatsTest {

    private static final long MS = 1_000_000L;

    @Test
    void countsGoalsMistakesAndDurationsBetweenGoals() {
        AtomicLong now = new AtomicLong(1_000 * MS);
        SessionStats stats = new SessionStats(now::get);
        stats.addGoalsToReach(3);
        now.set(2_500 * MS);
        stats.goalReached();
        stats.mistake();
        now.set(3_300 * MS);
        stats.goalReached();
        assertThat(stats.goalsReachedProperty().get()).isEqualTo(2);
        assertThat(stats.goalsToReach()).isEqualTo(3);
        assertThat(stats.mistakes()).isEqualTo(1);
        assertThat(stats.durationsBetweenGoals(1_000 * MS)).containsExactly(1_500L, 800L);
    }
}
