package net.gazeplay.sdk.testkit;

import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSink;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceStatus;

/** Eye tracker driven by the test: each {@link #lookAt} call emits one sample, timestamped now. */
public final class ScriptedGazeSource implements GazeSource {

    private volatile GazeSink sink;

    @Override
    public String id() {
        return "scripted";
    }

    @Override
    public void start(GazeSink sink) {
        this.sink = sink;
    }

    /** Emits a valid sample at the given screen position. */
    public void lookAt(double screenX, double screenY) {
        GazeSink current = sink;
        if (current != null) {
            current.accept(GazeSample.at(screenX, screenY, System.nanoTime(), id()));
        }
    }

    /** Emits an invalid sample (eyes closed, user away). */
    public void lookAway() {
        GazeSink current = sink;
        if (current != null) {
            current.accept(GazeSample.invalid(System.nanoTime(), id()));
        }
    }

    @Override
    public void stop() {
        sink = null;
    }

    @Override
    public GazeSourceStatus status() {
        return sink == null ? GazeSourceStatus.STOPPED : GazeSourceStatus.RUNNING;
    }
}
