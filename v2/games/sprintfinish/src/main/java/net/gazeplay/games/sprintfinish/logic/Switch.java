package net.gazeplay.games.sprintfinish.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A switch and the doors it opens (v1 {@code Interrupteur}). Charging it shows a gauge that fills in the user's
 * fixation length; when full, the doors open (or close, every other time).
 */
public final class Switch {

    private final Box button;
    private final List<Box> doors = new ArrayList<>();
    private boolean activated;
    private boolean gaugeShown;
    private double progress;
    /** v1 {@code timelineProgressBar}: the last charge started, {@code null} before the first one. */
    private Charge current;

    Switch(Box button) {
        this.button = button;
    }

    /** The button: an obstacle, drawn "on" once activated. */
    public Box button() {
        return button;
    }

    public List<Box> doors() {
        return Collections.unmodifiableList(doors);
    }

    void addDoor(Box door) {
        doors.add(door);
    }

    /** Whether the doors are open (v1 {@code isInterrupteurActivated}; button picture "on"). */
    public boolean activated() {
        return activated;
    }

    void setActivated(boolean activated) {
        this.activated = activated;
    }

    /** Whether the gauge is shown (v1 opacity 1; hidden gauges still receive the gaze, as in v1). */
    public boolean gaugeShown() {
        return gaugeShown;
    }

    void setGaugeShown(boolean gaugeShown) {
        this.gaugeShown = gaugeShown;
    }

    /** Progress of the gauge, 0 to 1. */
    public double progress() {
        return progress;
    }

    void setProgress(double progress) {
        this.progress = progress;
    }

    Charge current() {
        return current;
    }

    void setCurrent(Charge charge) {
        current = charge;
    }

    /** Whether the last charge is filling the gauge (v1 {@code timelineProgressBar} {@code RUNNING}). */
    public boolean charging() {
        return current != null && current.running();
    }

    /**
     * One v1 {@code Timeline} filling the gauge. v1 started a new one at each start without stopping the previous
     * one (lost, it kept filling the gauge and still acted when full): kept here so that the behaviour is the same.
     */
    static final class Charge {
        private final Switch owner;
        private final long start;
        private boolean running = true;

        Charge(Switch owner, long start) {
            this.owner = owner;
            this.start = start;
        }

        Switch owner() {
            return owner;
        }

        long start() {
            return start;
        }

        boolean running() {
            return running;
        }

        void stop() {
            running = false;
        }
    }
}
