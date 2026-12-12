package net.gazeplay.games.gazeplayeval.logic;

import java.time.Duration;

/**
 * Gaze rules of a picture (v1 {@code PictureCard} and its {@code CustomInputEventHandlerMouse}), without JavaFX.
 * <ul>
 *   <li>A visit starts at the entry of the gaze, or at its first move when it was already there (v1
 *       {@code onEnteredOnceWhileMoved}: a picture enabled under a gaze that does not leave starts its gauge at the
 *       next sample); the exit stops the gauge and ends the visit.</li>
 *   <li>First the picture is <em>seen</em>: a gauge of {@link #SEE} (not the user's fixation length), after which
 *       the picture ignores the gaze until the game enables it again.</li>
 *   <li>Then it is <em>chosen</em>: a gauge of {@link #CHOOSE}; a chosen picture ignores the gaze for good.</li>
 *   <li>While ignored, entries, moves and exits are not even noted (v1 returned first).</li>
 * </ul>
 */
public final class CardState {

    /** v1 {@code valueProgressIndicator} before the picture is seen. */
    public static final Duration SEE = Duration.ofMillis(500);
    /** v1 {@code valueProgressIndicator} once the picture is seen. */
    public static final Duration CHOOSE = Duration.ofSeconds(2);

    /** What the gauge must do after an event. */
    public enum Gauge {
        /** Nothing changes. */
        NONE,
        /** Start (or restart) the gauge, for {@link #gaugeLength()}. */
        START,
        /** Stop and hide the gauge. */
        STOP
    }

    /** What a full gauge means. */
    public enum Done {
        /** The picture has been seen. */
        SEEN,
        /** The picture has been chosen. */
        CHOSEN
    }

    private boolean ignored;
    private boolean visiting;
    private boolean seen;
    private boolean chosen;

    /** The gaze enters the picture. */
    public Gauge entered() {
        if (ignored || chosen) {
            return Gauge.NONE;
        }
        visiting = true;
        return Gauge.START;
    }

    /** The gaze moves on the picture. */
    public Gauge moved() {
        if (ignored || chosen || visiting) {
            return Gauge.NONE;
        }
        visiting = true;
        return Gauge.START;
    }

    /** The gaze leaves the picture. */
    public Gauge exited() {
        if (ignored || chosen) {
            return Gauge.NONE;
        }
        visiting = false;
        return Gauge.STOP;
    }

    /** Length of the gauge started now. */
    public Duration gaugeLength() {
        return seen ? CHOOSE : SEE;
    }

    /** The gauge is full. */
    public Done gaugeFull() {
        if (seen) {
            chosen = true;
            return Done.CHOSEN;
        }
        seen = true;
        ignored = true;
        return Done.SEEN;
    }

    /** v1 {@code hideProgressIndicator} / {@code removeEventHandler}: the gaze is ignored. */
    public void ignore() {
        ignored = true;
    }

    /** v1 end of {@code DELAY_BEFORE_SELECTION_TIME}: the gaze counts again, a visit starts at the next move. */
    public void listen() {
        ignored = false;
        visiting = false;
    }

    public boolean seen() {
        return seen;
    }

    public boolean chosen() {
        return chosen;
    }

    public boolean ignored() {
        return ignored;
    }
}
