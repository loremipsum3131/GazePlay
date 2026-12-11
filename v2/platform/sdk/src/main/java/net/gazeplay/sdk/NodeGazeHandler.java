package net.gazeplay.sdk;

import net.gazeplay.gaze.GazeEventType;

/** Receives gaze events of one node, on the JavaFX thread. */
@FunctionalInterface
public interface NodeGazeHandler {

    /**
     * Called for each gaze event.
     *
     * @param type   enter, move or exit
     * @param localX horizontal gaze position in the node's local coordinates
     * @param localY vertical gaze position in the node's local coordinates
     */
    void handle(GazeEventType type, double localX, double localY);
}
