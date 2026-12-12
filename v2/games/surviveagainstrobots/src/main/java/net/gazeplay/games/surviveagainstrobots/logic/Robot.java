package net.gazeplay.games.surviveagainstrobots.logic;

/** A robot (v1 {@code Robot}): 100 x 100, wandering; red ones shoot at the player every 72 frames. */
public final class Robot extends Box {

    /** v1 {@code bulletSpeed}. */
    static final double BULLET_SPEED = 5;
    /** v1 {@code 60 * freqShoot} with {@code freqShoot = 1.2}. */
    static final int SHOT_FRAMES = 72;

    private final boolean shooter;
    private final long born;
    double speed;
    Dir horizontal;
    Dir vertical;
    int frames;
    int shotFrames;

    Robot(double x, double y, double speed, boolean shooter, long born) {
        super(x, y, 100, 100);
        this.speed = speed;
        this.shooter = shooter;
        this.born = born;
    }

    /** Whether it shoots (v1: red picture). */
    public boolean shooter() {
        return shooter;
    }

    /** Pixels per frame (halved by the "slow" bonus). */
    public double speed() {
        return speed;
    }

    /** Whether its v1 timer runs in {@code frame} (from the frame after its creation). */
    boolean runs(long frame) {
        return frame > born;
    }
}
