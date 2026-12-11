package net.gazeplay.gaze;

/** Receives gaze events for one target. Called on the thread that drives the {@link GazeDispatcher}. */
@FunctionalInterface
public interface GazeListener {

    /**
     * Called for each gaze event on the target.
     *
     * @param type   event type
     * @param sample sample that caused the event; for an {@link GazeEventType#EXITED} event caused by
     *               deactivation or unregistration it is the last sample seen on the target
     */
    void onGaze(GazeEventType type, GazeSample sample);
}
