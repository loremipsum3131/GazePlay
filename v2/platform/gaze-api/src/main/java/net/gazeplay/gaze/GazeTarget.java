package net.gazeplay.gaze;

/**
 * Something that can be looked at. The UI layer adapts its widgets (JavaFX nodes) to this interface,
 * which keeps the gaze logic independent from the UI toolkit and fully unit-testable.
 */
public interface GazeTarget {

    /**
     * Whether the target can currently receive gaze events (GAZE-COMPAT invariant 4). Disabled or detached
     * targets must return {@code false}. Visibility is <em>not</em> part of the rule: in v1, invisible nodes
     * kept receiving gaze events and about ten games rely on hidden gaze areas (see GAZE-COMPAT §2), so
     * the UI adapter must not treat {@code visible == false} as inactive.
     */
    boolean isActive();

    /** Whether the screen position is inside the target's shape. */
    boolean contains(double screenX, double screenY);
}
