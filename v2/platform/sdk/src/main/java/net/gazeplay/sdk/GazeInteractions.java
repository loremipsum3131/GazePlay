package net.gazeplay.sdk;

import javafx.scene.Node;

/**
 * Gaze interactions on nodes. The eye tracker and the mouse both produce these events (as in v1, where
 * a caregiver can use the mouse while the player uses the eye tracker): games never listen to mouse
 * events for interactions. Registrations are released when the game ends.
 */
public interface GazeInteractions {

    /**
     * Calls {@code action} once the gaze has stayed on {@code node} for the user's fixation length.
     * Equivalent to {@code onDwell(node, DwellSpec.of(settings().fixationLength()), action)}.
     */
    DwellRegistration onDwell(Node node, Runnable action);

    /** Calls {@code action} when a fixation described by {@code spec} completes on {@code node}. */
    DwellRegistration onDwell(Node node, DwellSpec spec, Runnable action);

    /** Low-level gaze events (enter / move / exit) on {@code node}, in the node's local coordinates. */
    GazeRegistration onGaze(Node node, NodeGazeHandler handler);

    /**
     * The same events as {@link #onGaze(Node, NodeGazeHandler)}, with the channel each one comes from (eye tracker
     * or pointer), for the v1 games that reacted differently to {@code GAZE_MOVED} and {@code MOUSE_MOVED} (room:
     * rotation step; draw: one tracker sample in five). Read only: the events, their order and what the other
     * targets receive are exactly those of {@code onGaze(node, handler)}.
     */
    GazeRegistration onGaze(Node node, ChannelGazeHandler handler);
}
