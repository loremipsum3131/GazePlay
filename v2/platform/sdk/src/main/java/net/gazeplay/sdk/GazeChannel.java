package net.gazeplay.sdk;

/**
 * Where a gaze event comes from. v1 games received two kinds of events with separate handlers ({@code GAZE_*} from
 * the eye tracker, {@code MOUSE_*} from the pointer) and a few of them reacted differently to each (room: rotation
 * step; draw: sampling of the strokes). Read with
 * {@link GazeInteractions#onGaze(javafx.scene.Node, ChannelGazeHandler)}; every other API treats both channels alike.
 */
public enum GazeChannel {

    /** The eye tracker (v1 {@code GAZE_ENTERED} / {@code GAZE_MOVED} / {@code GAZE_EXITED}), once per frame. */
    EYE_TRACKER,

    /**
     * The pointer (v1 {@code MOUSE_ENTERED} / {@code MOUSE_MOVED} / {@code MOUSE_EXITED}): the mouse of a caregiver,
     * or a program that moves the cursor from the eyes (mouse mode, Tobii Dynavox Computer Control, Eye Control).
     */
    POINTER
}
