package net.gazeplay.games.space.logic;

/**
 * An alien or a boss of v1: it patrols left and right; an alien also goes down or up now and then (3 s
 * {@code TranslateTransition}); a boss fades in for 1 s and blinks when hit.
 */
public final class Enemy {

    /** v1 vertical moves of the aliens: 3 s, linear. */
    static final long VERTICAL_MOVE = 3000;
    /** v1 boss fade-in. */
    static final long APPEAR = 1000;
    /** v1 boss blink when hit: 250 ms to half opacity, 250 ms back. */
    static final long BLINK_HALF = 250;

    private final boolean boss;
    private final double y;
    private final double width;
    private final double height;
    private final int picture;
    private final Patrol patrol;
    private final long created;
    private double moveFrom;
    private double moveTo;
    private long moveStart = Long.MIN_VALUE;
    private long blinkStart = Long.MIN_VALUE;

    Enemy(boolean boss, double x, double y, double width, double height, int picture, double areaWidth,
          double legMillis, long created) {
        this.boss = boss;
        this.y = y;
        this.width = width;
        this.height = height;
        this.picture = picture;
        this.patrol = new Patrol(x, width, areaWidth, legMillis, created);
        this.created = created;
    }

    /** Whether this is a boss. */
    public boolean isBoss() {
        return boss;
    }

    /** Picture of an alien (index in the v1 {@code alien} folder). */
    public int picture() {
        return picture;
    }

    public double x(long now) {
        return patrol.x(now);
    }

    /** The {@code y} of the v1 rectangle, without its vertical move (where its shots start). */
    public double baseY() {
        return y;
    }

    /** v1 {@code translateY}: the vertical move of an alien. */
    public double translateY(long now) {
        if (moveStart == Long.MIN_VALUE) {
            return 0;
        }
        double fraction = Math.min(1, (double) (now - moveStart) / VERTICAL_MOVE);
        return moveFrom + (moveTo - moveFrom) * fraction;
    }

    /** v1 {@code moveToLower} / {@code moveToUpper}: a 3 s move from where it is to {@code target}. */
    void moveTo(double target, long now) {
        moveFrom = translateY(now);
        moveTo = target;
        moveStart = now;
    }

    void blink(long now) {
        blinkStart = now;
    }

    /** Opacity of a boss: the blink of the last hit, else the fade-in, else 1 (the animation started last wins). */
    public double opacity(long now) {
        long sinceBlink = now - blinkStart;
        if (blinkStart != Long.MIN_VALUE && sinceBlink < 2 * BLINK_HALF) {
            return sinceBlink < BLINK_HALF ? 1 - 0.5 * sinceBlink / BLINK_HALF
                : 0.5 + 0.5 * (sinceBlink - BLINK_HALF) / BLINK_HALF;
        }
        if (boss && now - created < APPEAR) {
            return Math.max(0, (double) (now - created) / APPEAR);
        }
        return 1;
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }

    /** v1 {@code boundsInParent}. */
    public Box box(long now) {
        return new Box(x(now), y + translateY(now), width, height);
    }
}
