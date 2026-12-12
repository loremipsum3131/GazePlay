package net.gazeplay.games.surviveagainstrobots.logic;

/** The player (v1 {@code Player}): 100 x 85, starting at (500, 500). */
public final class Player extends Box {

    /** v1 {@code playerFireRate}: a shot every 30 frames ({@code 60 * 0.5}). */
    static final double FIRE_RATE = 0.5;
    /** Fire rate with the bonus. */
    static final double FAST_FIRE_RATE = 0.25;
    /** v1 {@code acceleration} of the keyboard moves. */
    static final double ACCELERATION = 0.5;

    final double speed;
    final double bulletSpeed;
    final int picture;
    double fireRate = FIRE_RATE;
    boolean dead;
    int frames;
    // keyboard (v1 initKey / playerMove)
    Dir horizontal;
    Dir vertical;
    double dirX;
    double dirY;
    double speedX;
    double speedY;

    Player(boolean pointer, int picture) {
        super(500, 500, 100, 85);
        this.speed = pointer ? 5 : 8;
        this.bulletSpeed = pointer ? (speed + 5) * 1.8 : speed * 1.8;
        this.picture = picture;
    }

    /** Index of its picture (v1 {@code PlayerEnum}: red, green, orange, yellow). */
    public int picture() {
        return picture;
    }

    /** Shots per second / 60 (v1 {@code freqShoot}). */
    public double fireRate() {
        return fireRate;
    }
}
