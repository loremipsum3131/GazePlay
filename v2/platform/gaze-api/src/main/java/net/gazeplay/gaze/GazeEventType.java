package net.gazeplay.gaze;

/** Same semantics as the v1 {@code GazeEvent} types (GAZE-COMPAT invariant 2). */
public enum GazeEventType {
    /** The gaze entered the target. */
    ENTERED,
    /** The gaze moved while staying on the target. */
    MOVED,
    /** The gaze left the target, or the target became inactive or was unregistered while looked at. */
    EXITED
}
