package net.gazeplay.games.space.logic;

/**
 * The left and right movement of v1 {@code Alien} and {@code Boss}: two timelines of {@code legMillis} each, from the
 * starting abscissa to the right limit, then from the right limit to the left one and back, the first one played from
 * {@code (rightLimit % 5) * legMillis / 5}. The limits cover half the free width, on the side where the enemy appears.
 */
public final class Patrol {

    private final double start;
    private final double left;
    private final double right;
    private final double legMillis;
    private final double offset;
    private final long created;

    /**
     * @param x          abscissa where the enemy appears
     * @param width      its width
     * @param areaWidth  width of the game area
     * @param legMillis  duration of a leg (v1 {@code speed * 2} seconds)
     * @param created    time of the appearance
     */
    public Patrol(double x, double width, double areaWidth, double legMillis, long created) {
        double area = areaWidth - width;
        double leftLimit = 0;
        if (x > 3 * area / 4) {
            leftLimit = x - area / 2;
        } else if (x > area / 4) {
            leftLimit = x - area / 4;
        }
        this.start = x;
        this.left = leftLimit;
        this.right = leftLimit + area / 2;
        this.legMillis = legMillis;
        this.offset = (right % 5) * legMillis / 5;
        this.created = created;
    }

    /** Abscissa at {@code now}. */
    public double x(long now) {
        double t = Math.max(0, now - created) + offset;
        if (t < legMillis) {
            // First leg: from where it appeared to the right limit.
            return start + (right - start) * t / legMillis;
        }
        double sinceFirst = t - legMillis;
        long leg = (long) (sinceFirst / legMillis);
        double fraction = (sinceFirst - leg * legMillis) / legMillis;
        return leg % 2 == 0 ? right + (left - right) * fraction : left + (right - left) * fraction;
    }

    public double left() {
        return left;
    }

    public double right() {
        return right;
    }
}
