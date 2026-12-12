package net.gazeplay.games.catchbloobloop.logic;

import net.gazeplay.sdk.GazeChannel;

import java.util.EnumSet;
import java.util.Set;

/**
 * The life of one BlooBloop: hidden, waiting, tickled (a fixation in progress), caught (celebrating), leaving, then
 * hidden again until he reappears elsewhere.
 * <p>
 * Arming (GAZE-COMPAT §2 bis: a target that appears under a still gaze must never fire by itself): the cycle follows
 * which gaze channels (eye tracker, pointer) are on BlooBloop's gaze area, hidden or not. When he appears with no
 * channel on him, he is armed at once; otherwise he is armed only once every channel has left him. Until then, a
 * fixation neither tickles nor catches him.
 */
public final class CatchCycle {

    /** Phases of a BlooBloop. */
    public enum Phase {
        /** Not shown: between a leave and the next appearance (and before the first). */
        HIDDEN,
        /** Shown, waiting for a look. */
        WAITING,
        /** A fixation is in progress on him. */
        TICKLED,
        /** The fixation completed: he celebrates. */
        CAUGHT,
        /** He vanishes. */
        LEAVING,
        /**
         * Every {@value CatchCycle#FLIGHT_EVERY} catches: he flies across the screen to his new place, lands and
         * wriggles; never catchable meanwhile (his gaze area moves with him).
         */
        FLYING
    }

    /** Every how many catches he flies to his new place instead of vanishing. */
    public static final int FLIGHT_EVERY = 3;

    private final Set<GazeChannel> onHim = EnumSet.noneOf(GazeChannel.class);
    private Phase phase = Phase.HIDDEN;
    private boolean armed;
    private int caught;

    public Phase phase() {
        return phase;
    }

    /** Whether a fixation may tickle and catch him: shown and not appeared under a gaze still resting on him. */
    public boolean armed() {
        return armed;
    }

    /** Whether a fixation on him shows a gauge and a tickle: shown, armed, not caught yet. */
    public boolean catchable() {
        return armed && (phase == Phase.WAITING || phase == Phase.TICKLED);
    }

    /** A channel entered or moved on his gaze area (also while he is hidden). */
    public void gazeOn(GazeChannel channel) {
        onHim.add(channel);
    }

    /** A channel left his gaze area: arms him once no channel is left on him. */
    public void gazeOff(GazeChannel channel) {
        onHim.remove(channel);
        if (!armed && onHim.isEmpty() && (phase == Phase.WAITING || phase == Phase.TICKLED)) {
            armed = true;
        }
    }

    /** Whether a channel is on his gaze area. */
    public boolean looked() {
        return !onHim.isEmpty();
    }

    /** He appears (or has landed and wriggled after a flight): armed only if no channel is on him. */
    public void appear() {
        if (phase != Phase.FLYING) {
            require(Phase.HIDDEN);
        }
        phase = Phase.WAITING;
        armed = onHim.isEmpty();
    }

    /** A fixation started: true if it tickles him (armed and waiting). */
    public boolean tickle() {
        if (phase == Phase.WAITING && armed) {
            phase = Phase.TICKLED;
            return true;
        }
        return false;
    }

    /** The fixation stopped before its end: true if he was tickled (he goes back to waiting). */
    public boolean stopTickling() {
        if (phase == Phase.TICKLED) {
            phase = Phase.WAITING;
            return true;
        }
        return false;
    }

    /** A fixation completed: true if it catches him (armed, waiting or tickled); false otherwise (ignored). */
    public boolean complete() {
        if (catchable()) {
            phase = Phase.CAUGHT;
            caught++;
            return true;
        }
        return false;
    }

    /** The celebration ended: he vanishes. */
    public void leave() {
        require(Phase.CAUGHT);
        phase = Phase.LEAVING;
    }

    /** How many times he has been caught in this game. */
    public int caught() {
        return caught;
    }

    /** Whether the catch just made calls for a flight (the 3rd, 6th, 9th... catch). */
    public boolean flightDue() {
        return caught > 0 && caught % FLIGHT_EVERY == 0;
    }

    /** The celebration ended and a flight is due: he flies away, disarmed until he has landed and wriggled. */
    public void fly() {
        require(Phase.CAUGHT);
        phase = Phase.FLYING;
        armed = false;
    }

    /** He has vanished: hidden and disarmed until the next appearance. */
    public void hide() {
        require(Phase.LEAVING);
        phase = Phase.HIDDEN;
        armed = false;
    }

    private void require(Phase expected) {
        if (phase != expected) {
            throw new IllegalStateException("Expected " + expected + ", was " + phase);
        }
    }
}
