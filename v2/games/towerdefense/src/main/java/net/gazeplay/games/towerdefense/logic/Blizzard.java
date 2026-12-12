package net.gazeplay.games.towerdefense.logic;

import java.time.Duration;

/**
 * The blizzard power (v1 {@code blizzardTl}, its cooldown timer and {@code endBlizzardTl}): it freezes the enemies
 * on the map for 5 s and can be used again once 30 whole seconds have passed. v1 measured the time with
 * {@code Duration.toSeconds()} (whole seconds): the cooldown disc shrinks by a thirtieth every second and
 * disappears at the 31st second. Times are in nanoseconds ({@link System#nanoTime()}).
 */
public final class Blizzard {

    /** v1 {@code BLIZZARD_COOLDOWN}. */
    public static final Duration COOLDOWN = Duration.ofSeconds(30);
    /** v1 {@code endBlizzardTl}. */
    public static final Duration LENGTH = Duration.ofSeconds(5);

    private boolean used;
    private long lastNanos;

    /** v1 enter test: never used, or at least 30 whole seconds since the last use. */
    public boolean isReady(long nowNanos) {
        return !used || wholeSeconds(nowNanos) >= COOLDOWN.toSeconds();
    }

    /** The blizzard starts now. */
    public void trigger(long nowNanos) {
        used = true;
        lastNanos = nowNanos;
    }

    /**
     * v1 cooldown disc: its angle, from 360 (just used) down to 0, or a negative value once it must be removed
     * (then the timer stopped).
     */
    public double cooldownAngle(long nowNanos) {
        double rate = 1 - (double) wholeSeconds(nowNanos) / COOLDOWN.toSeconds();
        return rate < 0 ? -1 : rate * 360;
    }

    private long wholeSeconds(long nowNanos) {
        return Duration.ofNanos(nowNanos - lastNanos).toSeconds();
    }
}
