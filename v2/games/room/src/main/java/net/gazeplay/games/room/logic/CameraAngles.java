package net.gazeplay.games.room.logic;

/**
 * Orientation of the camera of the room (v1 {@code Room}: {@code rotateX} and {@code rotateY}), turned a little at
 * each gaze or pointer move on an arrow. v1 steps: 0.25 degree per pointer move ({@code MOUSE_MOVED}), 0.1 degree
 * per eye-tracker move ({@code GAZE_MOVED}). The pitch stops at about 15 degrees up or down; the yaw turns freely,
 * reduced modulo 360 before each step, as in v1.
 */
public final class CameraAngles {

    /** v1 step of a pointer move, in degrees. */
    public static final double POINTER_STEP = 0.25;
    /** v1 step of an eye-tracker move, in degrees. */
    public static final double EYE_TRACKER_STEP = 0.1;
    /** v1 pitch limit, in degrees: no step up from {@code >= 15}, no step down from {@code <= -15}. */
    public static final double PITCH_LIMIT = 15;

    /** The four arrows around the view. */
    public enum Arrow {
        NORTH, SOUTH, WEST, EAST
    }

    private double pitch;
    private double yaw;

    /** Rotation around the X axis (v1 {@code rotateX}), in degrees. */
    public double pitch() {
        return pitch;
    }

    /** Rotation around the Y axis (v1 {@code rotateY}), in degrees. */
    public double yaw() {
        return yaw;
    }

    /** One move of the gaze or the pointer on {@code arrow}, turning by {@code step} degrees (v1 handlers). */
    public void move(Arrow arrow, double step) {
        switch (arrow) {
            case NORTH -> {
                if (pitch < PITCH_LIMIT) {
                    pitch += step;
                }
            }
            case SOUTH -> {
                if (pitch > -PITCH_LIMIT) {
                    pitch -= step;
                }
            }
            case WEST -> yaw = yaw % 360 - step;
            case EAST -> yaw = yaw % 360 + step;
        }
    }
}
