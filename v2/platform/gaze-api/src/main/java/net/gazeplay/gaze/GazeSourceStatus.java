package net.gazeplay.gaze;

/** Lifecycle and health of a {@link GazeSource}. */
public enum GazeSourceStatus {
    /** Created or stopped: no samples are produced. */
    STOPPED,
    /** Started and producing samples. */
    RUNNING,
    /** Started but the device is missing or failing; the application must stay usable (GAZE-COMPAT invariant 5). */
    UNAVAILABLE
}
