package net.gazeplay.gaze;

/**
 * Something that can be looked at. The UI layer adapts its widgets (JavaFX nodes) to this interface,
 * which keeps the gaze logic independent from the UI toolkit and fully unit-testable.
 */
public interface GazeTarget {

    /**
     * Whether the target can currently receive gaze events. Disabled, invisible or detached targets
     * must return {@code false} (GAZE-COMPAT invariant 4).
     */
    boolean isActive();

    /** Whether the screen position is inside the target's shape. */
    boolean contains(double screenX, double screenY);
}
