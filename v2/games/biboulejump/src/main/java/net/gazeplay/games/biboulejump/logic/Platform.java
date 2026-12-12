package net.gazeplay.games.biboulejump.logic;

/**
 * A platform of v1 ({@code Platform}, {@code MovingPlatform}): a cloud, a moving cloud or a bounce pad. Its collider is
 * its lower part ({@code colliderMarginUp}); only its height position changes with the scrolling, a moving cloud goes
 * left and right on its own.
 */
public final class Platform {

    /** What the platform is. */
    public enum Kind {
        /** v1 cloud: bounce factor 3, {@code bounce.wav}, collider on its lower half. */
        CLOUD,
        /** v1 {@code MovingPlatform}: a cloud that goes left and right. */
        MOVING_CLOUD,
        /** v1 bounce pad: a small platform on a cloud, bounce factor 6, {@code boing.wav}, collider on all of it. */
        BOUNCEPAD
    }

    /** v1 moving clouds: 2 s from one side to the other. */
    static final double HALF_PERIOD_SECONDS = 2;

    private final Kind kind;
    private final double width;
    private final double height;
    private final int picture;
    private double x;
    private double y;
    // Moving clouds only.
    private final double leftLimit;
    private final double rightLimit;
    private final double startSeconds;
    private final double createdSeconds;

    Platform(Kind kind, double x, double y, double width, double height, int picture) {
        this(kind, x, y, width, height, picture, x, x, 0, 0);
    }

    private Platform(Kind kind, double x, double y, double width, double height, int picture, double leftLimit,
                     double rightLimit, double startSeconds, double createdSeconds) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.picture = picture;
        this.leftLimit = leftLimit;
        this.rightLimit = rightLimit;
        this.startSeconds = startSeconds;
        this.createdSeconds = createdSeconds;
    }

    /**
     * v1 {@code MovingPlatform}: the cloud goes left and right over half the free width (the part of the screen
     * nearest to where it was drawn), starting at a time that depends on its right limit, as v1
     * ({@code playFrom((rightLimit % 5) * 2 / 5 s)}).
     *
     * @param areaWidth width of the game area
     * @param now       animation time of the creation, in seconds
     */
    static Platform moving(double x, double y, double width, double height, int picture, double areaWidth,
                           double now) {
        double area = areaWidth - width;
        double left = 0;
        if (x > 3 * area / 4) {
            left = x - area / 2;
        } else if (x > area / 4) {
            left = x - area / 4;
        }
        double right = left + area / 2;
        return new Platform(Kind.MOVING_CLOUD, left, y, width, height, picture, left, right,
            (right % 5d) * 2d / 5d, now);
    }

    /** Moves a moving cloud to where its animation is at {@code animationSeconds} (time scaled by the speed ratio). */
    void animate(double animationSeconds) {
        if (kind != Kind.MOVING_CLOUD) {
            return;
        }
        double phase = (startSeconds + animationSeconds - createdSeconds) % (2 * HALF_PERIOD_SECONDS);
        double distance = rightLimit - leftLimit;
        x = phase < HALF_PERIOD_SECONDS ? leftLimit + distance * phase / HALF_PERIOD_SECONDS
            : rightLimit - distance * (phase - HALF_PERIOD_SECONDS) / HALF_PERIOD_SECONDS;
    }

    void scroll(double difference) {
        y += difference;
    }

    /** v1 {@code isColliding}: whether the collider overlaps the rectangle. */
    boolean collides(double rx, double ry, double rw, double rh) {
        double cy = y + colliderMarginUp() * height;
        double ch = height * (1 - colliderMarginUp());
        return x < rx + rw && x + width > rx && cy < ry + rh && cy + ch > ry;
    }

    private double colliderMarginUp() {
        return kind == Kind.BOUNCEPAD ? 0 : 0.5;
    }

    /** v1 bounce factor: the bounce speed, in terminal velocities. */
    public int bounceFactor() {
        return kind == Kind.BOUNCEPAD ? 6 : 3;
    }

    /** Sound of a bounce on this platform. */
    public String sound() {
        return kind == Kind.BOUNCEPAD ? "sounds/boing.mp3" : "sounds/bounce.mp3";
    }

    public Kind kind() {
        return kind;
    }

    /** Index of the cloud picture (unused for a bounce pad). */
    public int picture() {
        return picture;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }
}
