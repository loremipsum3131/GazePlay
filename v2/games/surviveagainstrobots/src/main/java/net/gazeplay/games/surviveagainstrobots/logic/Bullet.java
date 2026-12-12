package net.gazeplay.games.surviveagainstrobots.logic;

/**
 * A bullet (v1 {@code Bullet}): 10 x 10, of the player or of a robot, going in a direction (arrow keys) or
 * towards a point. v1 moved it with a {@code Timeline} of 16 ms: one step every 16 ms since it was shot.
 */
public final class Bullet extends Box {

    /** v1 {@code KeyFrame(Duration.millis(16))}. */
    static final long STEP_NANOS = 16_000_000L;

    private final boolean fromPlayer;
    private final double speed;
    private final Dir direction;
    private final double stepX;
    private final double stepY;
    private final long born;
    private long steps;

    /** A bullet going {@code direction}. */
    Bullet(double x, double y, double speed, boolean fromPlayer, Dir direction, long born) {
        super(x, y, 10, 10);
        this.speed = speed;
        this.fromPlayer = fromPlayer;
        this.direction = direction;
        this.stepX = 0;
        this.stepY = 0;
        this.born = born;
    }

    /** v1 {@code startMovingTowardTarget}: towards ({@code targetX}, {@code targetY}) from its centre. */
    Bullet(double x, double y, double speed, boolean fromPlayer, double targetX, double targetY, long born) {
        super(x, y, 10, 10);
        this.speed = speed;
        this.fromPlayer = fromPlayer;
        this.direction = null;
        double angle = Math.atan2(targetY - (y + 5), targetX - (x + 5));
        this.stepX = speed * Math.cos(angle);
        this.stepY = speed * Math.sin(angle);
        this.born = born;
    }

    public boolean fromPlayer() {
        return fromPlayer;
    }

    double speed() {
        return speed;
    }

    /** Direction, or {@code null} for a bullet going towards a point. */
    Dir direction() {
        return direction;
    }

    double stepX() {
        return stepX;
    }

    double stepY() {
        return stepY;
    }

    /** Steps due at {@code now} and not done yet (they are then counted as done). */
    long due(long now) {
        long total = Math.max(0, (now - born) / STEP_NANOS);
        long due = total - steps;
        steps = total;
        return due;
    }
}
