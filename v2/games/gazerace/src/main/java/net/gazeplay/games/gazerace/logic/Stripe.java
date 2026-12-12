package net.gazeplay.games.gazerace.logic;

/**
 * v1 {@code BackgroundRoad}: a lane marking ({@link Body.Kind#LANE}) or, with two cones on it, an obstacle in the
 * middle of the road ({@link Body.Kind#CONE}). Both scroll with the road.
 */
public final class Stripe extends Body {

    /** Side of a cone picture (v1 {@code setFitWidth(50)}). */
    public static final double CONE_SIZE = 50;

    private final boolean horizontal;
    private final long born;
    double speed;
    private boolean stopped;

    Stripe(boolean obstacle, double x, double y, double width, double height, double speed, boolean horizontal,
           long born) {
        super(obstacle ? Kind.CONE : Kind.LANE, x, y, width, height, true);
        this.speed = speed;
        this.horizontal = horizontal;
        this.born = born;
    }

    /** v1 timer: scrolls by its speed at each frame from the frame after its creation. */
    void move(long frame, double areaHeight) {
        if (frame <= born || stopped) {
            return;
        }
        if (kind() == Kind.CONE) {
            // v1: the obstacle stops (out of sight) once its last cone is past the edge, after this move.
            if (horizontal ? rightConeX() < -100 : leftConeY() > areaHeight + 100) {
                stopped = true;
            }
        }
        if (horizontal) {
            x -= speed;
        } else {
            y += speed;
        }
    }

    /** Left (or top) cone: at the start of the stripe. */
    public double leftConeX() {
        return x;
    }

    public double leftConeY() {
        return y;
    }

    /** Right (or bottom) cone: at the end of the stripe. */
    public double rightConeX() {
        return horizontal ? x + width() - CONE_SIZE : x;
    }

    public double rightConeY() {
        return horizontal ? y : y + height() - CONE_SIZE;
    }
}
