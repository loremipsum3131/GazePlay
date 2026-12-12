package net.gazeplay.sdk;

import net.gazeplay.gaze.GazeEventType;

/**
 * Receives the gaze events of one node with their {@link GazeChannel}, on the JavaFX thread. Only for the v1 games
 * that treated the eye tracker and the pointer differently; otherwise use {@link NodeGazeHandler}.
 */
@FunctionalInterface
public interface ChannelGazeHandler {

    /**
     * Called for each gaze event. Each channel has its own enter / move / exit sequence, as in v1: the pointer can
     * enter a node the eye tracker has not entered.
     *
     * @param channel eye tracker or pointer
     * @param type    enter, move or exit
     * @param localX  horizontal position in the node's local coordinates
     * @param localY  vertical position in the node's local coordinates
     */
    void handle(GazeChannel channel, GazeEventType type, double localX, double localY);
}
