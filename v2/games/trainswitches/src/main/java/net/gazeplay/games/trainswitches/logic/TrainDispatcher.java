package net.gazeplay.games.trainswitches.logic;

/**
 * When the trains leave the cave, when the game pauses, and the score (v1 {@code TrainSwitches}: its
 * {@code java.util.Timer}s and {@code Instant}s, as perceived by the player). Times are in milliseconds, on any
 * monotonic clock; the game calls {@link #poll} at every frame.
 * <ul>
 * <li>The first train leaves 5 s after the start; then one every 3 s ({@link Mode#UNIQUE}: when the previous one
 * arrives), until the chosen number of trains has left.</li>
 * <li>{@link Mode#PAUSE}: a train that reaches a switch more than 3 s after the last resumption pauses the game
 * (no train leaves); on resumption, the next train leaves 3 s after the last one, at once if that time has
 * passed, then one every 3 s.</li>
 * <li>{@link Mode#INFINITE}: a train at the wrong station adds one train to send; if all had left, the next one leaves
 * 3 s after the last departure (at once if that time has passed), then one every 3 s.</li>
 * <li>The game is won when as many trains as were to be sent have reached a station.</li>
 * </ul>
 */
public final class TrainDispatcher {

    /** v1 {@code INITIAL_DELAY}: the countdown before the first train. */
    public static final long INITIAL_DELAY = 5000;
    /** v1 {@code DELAY_BETWEEN_TRAINS} (constant in v2: v1 changed it only with the in-game speed control). */
    public static final long DELAY_BETWEEN_TRAINS = 3000;
    /** v1 {@code PAUSE_DELAY}: no new pause within 3 s of a resumption. */
    public static final long PAUSE_DELAY = 3000;

    private static final long NONE = Long.MIN_VALUE;

    private final Mode mode;
    private int trainsToSend;
    private int trainsSent;
    private int correct;
    private int reached;
    private boolean paused;

    /** Time of the next departure (v1 timer), or {@link #NONE} when no timer runs. */
    private long nextDeparture;
    /** Whether the timer repeats every {@link #DELAY_BETWEEN_TRAINS} (v1 {@code schedule(task, delay, period)}). */
    private boolean repeating;
    private long lastDeparture;
    private long lastTimerStop;
    private long lastResume;

    /**
     * @param trains number of trains to send (v1 text field of the variant dialog)
     * @param now    start of the game
     */
    public TrainDispatcher(Mode mode, int trains, long now) {
        if (trains < 1) {
            throw new IllegalArgumentException("At least one train: " + trains);
        }
        this.mode = mode;
        this.trainsToSend = trains;
        this.lastResume = now;
        this.lastDeparture = now;
        this.lastTimerStop = now;
        schedule(now + INITIAL_DELAY, mode != Mode.UNIQUE);
    }

    private void schedule(long at, boolean repeat) {
        nextDeparture = at;
        repeating = repeat;
    }

    private void cancel(long now) {
        nextDeparture = NONE;
        lastTimerStop = now;
    }

    /** Whether a train leaves the cave at {@code now}; the caller then sends one train. */
    public boolean poll(long now) {
        if (nextDeparture == NONE || now < nextDeparture) {
            return false;
        }
        // java.util.Timer with a period: the next run is one period after this one.
        nextDeparture = repeating ? now + DELAY_BETWEEN_TRAINS : NONE;
        if (trainsSent >= trainsToSend) {
            return false;
        }
        lastDeparture = now;
        trainsSent++;
        if (trainsSent >= trainsToSend) {
            cancel(now);
        }
        return true;
    }

    /**
     * A train reached a switch at {@code now}: whether the game pauses ({@link Mode#PAUSE} only). Otherwise the
     * train goes on.
     */
    public boolean trainAtSwitch(long now) {
        if (mode == Mode.PAUSE && now - lastResume > PAUSE_DELAY && !paused) {
            paused = true;
            cancel(now);
            return true;
        }
        return false;
    }

    /** The player resumed the game at {@code now}. Does nothing when the game is not paused. */
    public void resume(long now) {
        if (!paused) {
            return;
        }
        lastResume = now;
        paused = false;
        long elapsed = lastTimerStop - lastDeparture;
        schedule(now + (elapsed > DELAY_BETWEEN_TRAINS ? 0 : DELAY_BETWEEN_TRAINS - elapsed), true);
    }

    /**
     * A train reached a station at {@code now}, of its own colour ({@code correctStation}) or not.
     *
     * @return whether the game is won
     */
    public boolean arrived(boolean correctStation, long now) {
        if (correctStation) {
            correct++;
        } else if (mode == Mode.INFINITE) {
            boolean allSent = trainsSent >= trainsToSend;
            trainsToSend++;
            if (allSent) {
                long sinceStop = now - lastTimerStop;
                schedule(now + (sinceStop >= DELAY_BETWEEN_TRAINS ? 0 : DELAY_BETWEEN_TRAINS - sinceStop), true);
            }
        }
        if (mode == Mode.UNIQUE && trainsSent < trainsToSend) {
            schedule(now, false);
        }
        reached++;
        return isWon();
    }

    /** Whether as many trains as were to be sent have reached a station. */
    public boolean isWon() {
        return reached >= trainsToSend;
    }

    public boolean isPaused() {
        return paused;
    }

    /** Trains that reached their own station. */
    public int correct() {
        return correct;
    }

    /** Trains that reached a station. */
    public int reached() {
        return reached;
    }

    public int trainsSent() {
        return trainsSent;
    }

    public int trainsToSend() {
        return trainsToSend;
    }
}
