package net.gazeplay.core.session;

import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import net.gazeplay.sdk.GameStats;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * Statistics of one game session: goals, mistakes and the time of each goal, saved by {@link GameSession}
 * when the game ends (ADR-0011).
 */
public final class SessionStats implements GameStats {

    /** Goal times kept at most (more than one goal per second for a day). */
    static final int MAX_GOAL_TIMES = 100_000;

    private final ReadOnlyIntegerWrapper goalsReached = new ReadOnlyIntegerWrapper(this, "goalsReached");
    private final LongSupplier clock;
    private final List<Long> goalTimes = new ArrayList<>();
    private int goalsToReach;
    private int mistakes;

    public SessionStats() {
        this(System::nanoTime);
    }

    /** Statistics whose goal times come from {@code clock} ({@link System#nanoTime()} time base). */
    SessionStats(LongSupplier clock) {
        this.clock = clock;
    }

    @Override
    public void addGoalsToReach(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative: " + count);
        }
        goalsToReach += count;
    }

    @Override
    public void goalReached() {
        if (goalTimes.size() < MAX_GOAL_TIMES) {
            goalTimes.add(clock.getAsLong());
        }
        goalsReached.set(goalsReached.get() + 1);
    }

    @Override
    public void mistake() {
        mistakes++;
    }

    @Override
    public ReadOnlyIntegerProperty goalsReachedProperty() {
        return goalsReached.getReadOnlyProperty();
    }

    @Override
    public int goalsToReach() {
        return goalsToReach;
    }

    /** Number of mistakes so far. */
    public int mistakes() {
        return mistakes;
    }

    /**
     * Milliseconds from {@code startNanos} to the first goal, then between consecutive goals (v1
     * {@code RoundsDurationReport.durationBetweenGoals}).
     */
    public List<Long> durationsBetweenGoals(long startNanos) {
        List<Long> durations = new ArrayList<>(goalTimes.size());
        long previous = startNanos;
        for (long time : goalTimes) {
            durations.add(Math.max(0, (time - previous) / 1_000_000));
            previous = time;
        }
        return durations;
    }
}
