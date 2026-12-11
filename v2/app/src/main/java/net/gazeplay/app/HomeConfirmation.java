package net.gazeplay.app;

import java.time.Duration;

/**
 * Leaving a game when the pointer is moved by the gaze through another program (TD Control, Eye Control):
 * that program may click wherever the user looks, so a gaze resting in the corner of the home button would
 * leave the game. A press on the home button only shows a confirmation, placed elsewhere on the screen, that
 * must be pressed within {@link #WINDOW}; a press coming too soon after the first one (a double click, not a
 * decision) is ignored.
 */
final class HomeConfirmation {

    /** How long the confirmation stays available. */
    static final Duration WINDOW = Duration.ofSeconds(3);
    /** A confirmation sooner than this is the same gesture as the first press. */
    static final Duration MINIMUM_DELAY = Duration.ofMillis(300);

    private long askedAt = Long.MIN_VALUE;

    /** The home button was pressed at {@code now} (nanoseconds): the confirmation is shown. */
    void ask(long now) {
        askedAt = now;
    }

    /** Whether the confirmation is still offered at {@code now}. */
    boolean offered(long now) {
        return askedAt != Long.MIN_VALUE && now - askedAt <= WINDOW.toNanos();
    }

    /** The confirmation was pressed at {@code now}: whether the game must be left. */
    boolean confirm(long now) {
        if (!offered(now) || now - askedAt < MINIMUM_DELAY.toNanos()) {
            return false;
        }
        askedAt = Long.MIN_VALUE;
        return true;
    }

    /** Forgets a pending confirmation (new game, time out). */
    void reset() {
        askedAt = Long.MIN_VALUE;
    }
}
