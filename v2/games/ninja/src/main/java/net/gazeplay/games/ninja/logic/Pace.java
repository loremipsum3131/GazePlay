package net.gazeplay.games.ninja.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Times between hits and adaptive length of the {@code DYNAMIC_} variants, with the exact v1 rules
 * ({@code ninja.Target.move} reading the durations between goals of the v1 {@code ShootGamesStats}).
 * Pure logic, unit-tested; times are in milliseconds from any fixed origin.
 */
public final class Pace {

    /** v1 initial adaptive length. */
    public static final long INITIAL_LENGTH_MS = 3000;
    /** v1 {@code ShootGamesStats}: a hit sooner than this after the previous round start is not counted. */
    static final long ACCIDENTAL_SHOT_MS = 100;
    private static final int WINDOW = 3;
    private static final long STEP_MS = 400;

    private final List<Long> durationsBetweenGoals = new ArrayList<>();
    private long length = INITIAL_LENGTH_MS;
    private long roundStart;

    /** A new round starts: a new target to hit (v1 {@code incrementNumberOfGoalsToReach}). */
    public void roundStarted(long nowMs) {
        roundStart = nowMs;
    }

    /**
     * The target is hit (v1 {@code incrementNumberOfGoalsReached}).
     *
     * @return whether the hit counts as a goal: v1 does not count a hit less than 100 ms after the round start
     */
    public boolean hit(long nowMs) {
        long duration = nowMs - roundStart;
        roundStart = nowMs;
        if (duration < ACCIDENTAL_SHOT_MS) {
            return false;
        }
        durationsBetweenGoals.add(duration);
        return true;
    }

    /**
     * Adapts the length before a move of a {@code DYNAMIC_} variant and returns it. v1: at every move, when the
     * number of counted hits is a non-zero multiple of 3, three last hits within 1 s each make the moves 400 ms
     * shorter, three last hits after 2 s or more each make them 400 ms longer; from 3 s, the length thus stays
     * between 0.6 s and 11.8 s. The rule applies at every move, so it repeats while no new hit changes the last
     * three.
     */
    public long adaptLength() {
        if (500 < length && length < 12_000) {
            int size = durationsBetweenGoals.size();
            if (size % WINDOW == 0 && size != 0) {
                int compare = 0;
                for (int i = 0; i < WINDOW; i++) {
                    long duration = durationsBetweenGoals.get(size - 1 - i);
                    if (duration <= 1000) {
                        compare++;
                    }
                    if (duration >= 2000) {
                        compare--;
                    }
                }
                if (compare == WINDOW && length > 600) {
                    length -= STEP_MS;
                }
                if (compare == -WINDOW && length < 11_800) {
                    length += STEP_MS;
                }
            }
        }
        return length;
    }

    /** Current adaptive length. */
    public long length() {
        return length;
    }
}
