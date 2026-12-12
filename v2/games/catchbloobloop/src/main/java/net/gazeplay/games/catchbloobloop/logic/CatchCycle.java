package net.gazeplay.games.catchbloobloop.logic;

import net.gazeplay.sdk.GazeChannel;

import java.util.EnumSet;
import java.util.Set;

/**
 * The life of one BlooBloop: hidden, waiting, tickled (a fixation in progress), caught (celebrating), leaving, then
 * hidden again until he reappears elsewhere.
 * <p>
 * Arming, channel by channel (GAZE-COMPAT §2 bis: a target that appears under a still gaze must never fire by itself;
 * the same rule as {@code registerDwellArmedAfterLeave} of the menu): the cycle follows which gaze channels (eye
 * tracker, pointer) are on BlooBloop's gaze area, hidden or not. When he appears, each channel that is not on him is
 * armed at once; a channel resting on him is armed only once it has left him. A fixation counts when a channel on
 * him is armed: a mouse left still on him (pointer channel, never leaving) never stops the eye tracker from catching
 * him, and a gaze resting where he reappeared never catches him before it has left him.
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

    /**
     * Smallest move, in pixels, that tells a real pointer move from a pointer resting where he appeared: JavaFX
     * repeats the last pointer event at the same place when the scene changes under a still pointer; any real move
     * of the pointer (a mouse, or a cursor driven from the eyes, which always trembles a little) changes it.
     */
    public static final double REAL_MOVE = 1;

    private final Set<GazeChannel> onHim = EnumSet.noneOf(GazeChannel.class);
    private final Set<GazeChannel> armed = EnumSet.noneOf(GazeChannel.class);
    private Phase phase = Phase.HIDDEN;
    private int caught;
    /** Moved meanwhile (window resized): no channel armed until {@link #settle()}. */
    private boolean settling;
    /**
     * A real move of the pointer has been seen (or the first appearance is over). Before that, a pointer on him may
     * be a pointer that was resting there when the game started: JavaFX reports such a hover late (after the
     * appearance), so it must not catch him by itself.
     */
    private boolean pointerProven;
    private boolean pointerParked;
    /** The pointer was armed when it parked: its hover was reported late, after the appearance. */
    private boolean pointerArmedBeforePark;
    private double parkedX;
    private double parkedY;

    public Phase phase() {
        return phase;
    }

    /**
     * Whether a fixation now would count: one of the channels on him is armed (with no channel on him: whether a
     * channel arriving could be armed).
     */
    public boolean armed() {
        if (onHim.isEmpty()) {
            return !armed.isEmpty();
        }
        return onHim.stream().anyMatch(armed::contains);
    }

    /** Whether {@code channel} may tickle and catch him. */
    public boolean armed(GazeChannel channel) {
        return armed.contains(channel);
    }

    /** Whether a fixation on him shows a gauge and a tickle: shown, armed, not caught yet. */
    public boolean catchable() {
        return armed() && shown();
    }

    private boolean shown() {
        return phase == Phase.WAITING || phase == Phase.TICKLED;
    }

    /** A channel entered or moved on his gaze area (also while he is hidden). */
    public void gazeOn(GazeChannel channel) {
        onHim.add(channel);
    }

    /**
     * The pointer entered or moved on his gaze area at ({@code x}, {@code y}). Until a real pointer move has been
     * seen, a pointer arriving on him is taken as resting there: it does not arm him until it moves by
     * {@link #REAL_MOVE} pixels or leaves him (the eye tracker is not concerned).
     */
    public void pointerOn(double x, double y) {
        gazeOn(GazeChannel.POINTER);
        if (pointerProven) {
            return;
        }
        if (!pointerParked) {
            pointerParked = true;
            parkedX = x;
            parkedY = y;
            pointerArmedBeforePark = armed.remove(GazeChannel.POINTER);
        } else if (Math.hypot(x - parkedX, y - parkedY) >= REAL_MOVE) {
            pointerProven = true;
            pointerParked = false;
            // Armed again only if it was armed: hover reported late, after the appearance. A pointer already on him
            // before he appeared stays disarmed until it leaves him, like any channel resting where he appears.
            if (pointerArmedBeforePark) {
                arm(GazeChannel.POINTER);
            }
        }
    }

    /** A channel left his gaze area: that channel is armed (the other one keeps its own state). */
    public void gazeOff(GazeChannel channel) {
        onHim.remove(channel);
        if (channel == GazeChannel.POINTER) {
            // A real exit: the pointer moved (he never moves while shown).
            pointerProven = true;
            pointerParked = false;
        }
        arm(channel);
    }

    private void arm(GazeChannel channel) {
        if (!settling && shown()) {
            armed.add(channel);
        }
    }

    /** Whether a channel is on his gaze area. */
    public boolean looked() {
        return !onHim.isEmpty();
    }

    /**
     * He appears (or has landed and wriggled after a flight): each channel not on him is armed; a channel on him is
     * armed once it has left him.
     */
    public void appear() {
        if (phase != Phase.FLYING) {
            require(Phase.HIDDEN);
        }
        phase = Phase.WAITING;
        armFree();
    }

    /** Arms every channel that is not on him (a still pointer of the first appearance excepted). */
    private void armFree() {
        armed.clear();
        for (GazeChannel channel : GazeChannel.values()) {
            if (!onHim.contains(channel) && !(channel == GazeChannel.POINTER && pointerParked)) {
                armed.add(channel);
            }
        }
    }

    /**
     * He is moved while waiting (the game area was resized): disarmed until {@link #settle()}, so that a gaze resting
     * where he lands never catches him by itself. Only while waiting: never during a fixation.
     */
    public void relocate() {
        require(Phase.WAITING);
        armed.clear();
        settling = true;
    }

    /** Settled at his new place (the gaze channels are known there): each channel not on him is armed. */
    public void settle() {
        if (settling) {
            settling = false;
            if (shown()) {
                armFree();
            }
        }
    }

    /** A fixation started: true if it tickles him (armed and waiting). */
    public boolean tickle() {
        if (phase == Phase.WAITING && armed()) {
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
        armed.clear();
        firstAppearanceOver();
    }

    /** He has vanished: hidden and disarmed until the next appearance. */
    public void hide() {
        require(Phase.LEAVING);
        phase = Phase.HIDDEN;
        armed.clear();
        firstAppearanceOver();
    }

    /** After the first appearance, he moves at least 800 ms before each appearance: the hover is known by then. */
    private void firstAppearanceOver() {
        pointerProven = true;
        pointerParked = false;
        settling = false;
    }

    private void require(Phase expected) {
        if (phase != expected) {
            throw new IllegalStateException("Expected " + expected + ", was " + phase);
        }
    }
}
