package net.gazeplay.games.towerdefense.logic;

/**
 * A shot (v1 {@code Projectile}) or a missile (v1 {@code Missile}: stops and explodes at the first enemy it
 * touches, its explosion lasting 8 pictures of 6 frames).
 */
public final class Projectile {

    /** Pictures of the explosion sprite (v1 {@code getFrameIndex() >= 8}). */
    public static final int EXPLOSION_FRAMES = 8;

    private final boolean missile;
    private double x;
    private double y;
    private final double size;
    private final double speedX;
    private final double speedY;
    private final double damage;
    private final double rotation;
    private boolean active = true;
    private int frameIndex;
    private int tick;

    private Projectile(boolean missile, double x, double y, double speedX, double speedY, double size, double damage,
                       double rotation) {
        this.missile = missile;
        this.x = x;
        this.y = y;
        this.speedX = speedX;
        this.speedY = speedY;
        this.size = size;
        this.damage = damage;
        this.rotation = rotation;
    }

    /** v1 {@code new Projectile(...)}. */
    public static Projectile shot(double x, double y, double speedX, double speedY, double size, double damage) {
        return new Projectile(false, x, y, speedX, speedY, size, damage, 0);
    }

    /** v1 {@code new Missile(...)} (size 1). */
    public static Projectile missile(double x, double y, double speedX, double speedY, double rotation,
                                     double damage) {
        return new Projectile(true, x, y, speedX, speedY, 1, damage, rotation);
    }

    /** v1 {@code move}: a missile that exploded advances its explosion instead (a picture every 6 frames). */
    public void move() {
        if (!missile || active) {
            x += speedX;
            y += speedY;
        } else if (tick++ >= 5) {
            frameIndex++;
            tick = 0;
        }
    }

    /** Whether it is a missile. */
    public boolean isMissile() {
        return missile;
    }

    /** Position, in tiles (the corner of the drawing). */
    public double x() {
        return x;
    }

    /** Position, in tiles. */
    public double y() {
        return y;
    }

    /** v1 {@code getSize}. */
    public double size() {
        return size;
    }

    /** Damage to the enemy it hits (shots only). */
    public double damage() {
        return damage;
    }

    /** Missile: angle of its picture. */
    public double rotation() {
        return rotation;
    }

    /** Missile: flying (not exploded yet). */
    public boolean isActive() {
        return active;
    }

    void explode() {
        active = false;
    }

    /** Missile: picture of the explosion. */
    public int frameIndex() {
        return frameIndex;
    }

    /**
     * v1 {@code getHitbox().getBoundsInLocal()}: the bounds of a circle of radius {@code size} around (x, y) for
     * a shot; for a missile, a 0.2 x 0.7 rectangle (v1 rotated it, which does not change its local bounds).
     */
    public Geometry.Rect hitboxBounds() {
        if (missile) {
            return new Geometry.Rect(x + 0.4, y + 0.15, 0.2, 0.7);
        }
        return new Geometry.Circle(x, y, size).bounds();
    }
}
