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
}
