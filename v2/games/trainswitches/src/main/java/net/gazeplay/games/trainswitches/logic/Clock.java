package net.gazeplay.games.trainswitches.logic;

/** Timings of the display (v1 timers and timelines), as pure functions of the elapsed time in milliseconds. */
public final class Clock {

    /** v1 locomotive timeline: one picture change every 300 ms. */
    public static final long LOCO_FRAME = 300;
    /** v1 stopwatch: first tick 5 s after the start (end of the countdown), then one per second. */
    public static final long STOPWATCH_START = TrainDispatcher.INITIAL_DELAY;

    private Clock() {
    }

    /**
     * Seconds shown by the stopwatch {@code elapsed} ms after the start, or -1 before its first tick (empty text).
     * v1: {@code schedule(task, 5000, 1000)}, the task adds one second: "0:01" at 5 s.
     */
    public static int stopwatchSeconds(long elapsed) {
        return elapsed < STOPWATCH_START ? -1 : (int) ((elapsed - STOPWATCH_START) / 1000) + 1;
    }

    /** v1 stopwatch text: minutes, colon, seconds on two digits ("0:07", "12:34"). */
    public static String stopwatchText(int seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    /**
     * Picture (0 or 1) of a locomotive {@code elapsed} ms after it was created. v1: at the k-th tick of its timeline
     * the picture becomes {@code images[(k - 1) % 2]}, so the first one stays 600 ms, then they alternate every 300 ms.
     */
    public static int locoPicture(long elapsed) {
        long ticks = elapsed / LOCO_FRAME;
        return ticks < 2 ? 0 : (int) ((ticks - 1) % 2);
    }
}
