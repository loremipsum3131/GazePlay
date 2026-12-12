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

    /**
     * Makes {@code layer} modal for the gaze until the returned registration is closed (or the game ends): every gaze
     * target of the game outside {@code layer} and not one of its ancestors (registered with this object, before or
     * during the modal period) is disabled ({@link Node#setDisable}), so that neither the eye tracker nor the pointer
     * selects anything behind it, and enabled again when the registration is closed if it is still disabled; when
     * another open modal layer still covers it, closing that layer enables it. A target already disabled when the
     * layer opens stays disabled.
     * <p>
     * Rules for the game: while the layer is open, do not change the {@code disable} flag of the targets it covers
     * (a target the game disables meanwhile is enabled again when the layer closes): change it after closing the
     * layer. Put the layer's targets in the layer <em>before</em> calling this (whether a target is covered is decided
     * when the layer opens or when the target is registered). A nested layer must descend from the previous one: a
     * sibling layer would see the targets of the first one disabled.
     * <p>
     * For an overlay built inside {@link GameContext#root()} (v1 colors: the custom colour dialog, a second window in
     * v1): add {@code layer} last, give it a background that covers the game area (the pointer then never reaches the
     * nodes behind), put and register its own targets, then call this.
     * <p>
     * Why this is needed: as in v1, the eye tracker reaches every target under the gaze whatever is drawn above it,
     * and only the target's <em>own</em> {@code disable} flag stops it (disabling a parent does not), so an overlay
     * alone would let a fixation select a target hidden behind it. Disabled JavaFX controls look disabled. A target
     * enabled again under a gaze that has not moved starts its fixation, as any target enabled under the gaze
     * (GAZE-COMPAT §2 bis).
     *
     * @param layer the node whose targets stay active (it and its descendants)
     */
    GazeRegistration modal(Node layer);
}
