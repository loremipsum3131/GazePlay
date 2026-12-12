package net.gazeplay.games.colors.logic;

/**
 * v1 {@code ColorsGame.CustomEventHandler}: where the gaze rests on the picture. The fixation restarts only when the
 * gaze leaves a square of {@link #GAZE_MOVING_THRESHOLD} pixels around the point where it started; the zone filled
 * at the end is the one under the last position.
 */
public final class GazeAnchor {

    /** v1: distance in pixels between two gaze positions to consider that the gaze is moving. */
    public static final double GAZE_MOVING_THRESHOLD = 25;

    private double originX;
    private double originY;
    private double currentX;
    private double currentY;

    /** The gaze (or the pointer) enters the picture: the fixation starts here. */
    public void enter(double x, double y) {
        currentX = x;
        currentY = y;
        originX = x;
        originY = y;
    }

    /**
     * The gaze moves on the picture.
     *
     * @return true when it moved far from where the fixation started: the fixation restarts from here
     */
    public boolean move(double x, double y) {
        currentX = x;
        currentY = y;
        boolean near = originX - GAZE_MOVING_THRESHOLD < currentX && originX + GAZE_MOVING_THRESHOLD > currentX
            && originY - GAZE_MOVING_THRESHOLD < currentY && originY + GAZE_MOVING_THRESHOLD > currentY;
        if (near) {
            return false;
        }
        originX = currentX;
        originY = currentY;
        return true;
    }

    /** Last position of the gaze. */
    public double x() {
        return currentX;
    }

    /** Last position of the gaze. */
    public double y() {
        return currentY;
    }
}
