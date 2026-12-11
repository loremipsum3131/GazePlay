package net.gazeplay.games.spotthedifferences.logic;

/**
 * When a difference is found by the gaze, with the v1 rule ({@code spotthedifferences.Difference}): the gaze enters
 * the circle, then the first gaze move more than {@value #GAZE_TIME_MILLIS} ms after the entry finds the difference;
 * leaving the circle cancels. The time is fixed (it does not depend on the user's fixation length) and nothing is
 * shown while the gaze rests on the circle. As v1 reacts to moves only, a mouse resting still on the circle finds
 * nothing until it moves again (an eye tracker sends moves continuously). Pure logic: the caller gives the time.
 */
public final class DifferenceGaze {

    /** v1 {@code Difference.GAZE_TIME}. */
    public static final long GAZE_TIME_MILLIS = 1000;

    private boolean watching;
    private long enteredAt;

    /** The gaze entered the circle at {@code nowMillis}. */
    public void entered(long nowMillis) {
        watching = true;
        enteredAt = nowMillis;
    }

    /** The gaze left the circle. */
    public void exited() {
        watching = false;
    }

    /**
     * The gaze moved on the circle at {@code nowMillis}.
     *
     * @return {@code true} if this move finds the difference (then the timer is reset, as in v1)
     */
    public boolean moved(long nowMillis) {
        if (watching && nowMillis - enteredAt > GAZE_TIME_MILLIS) {
            watching = false;
            return true;
        }
        return false;
    }
}
