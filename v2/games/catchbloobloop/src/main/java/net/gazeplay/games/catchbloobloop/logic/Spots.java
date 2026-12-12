package net.gazeplay.games.catchbloobloop.logic;

import java.util.random.RandomGenerator;

/**
 * Where BlooBloop appears: a random place of the game area where his whole box (and the gauge around it) fits, far
 * from the previous one, so that he never reappears under a gaze that stayed where he was caught.
 */
public final class Spots {

    /** Minimum distance between two successive places, as a fraction of the diagonal of the game area. */
    public static final double MIN_DISTANCE_RATIO = 1.0 / 3;
    /** Random candidates tried before keeping the farthest one. */
    static final int ATTEMPTS = 64;

    private Spots() {
    }

    /** A place: the centre of BlooBloop's box, in the coordinates of the game area. */
    public record Spot(double x, double y) {

        public double distanceTo(Spot other) {
            return Math.hypot(x - other.x, y - other.y);
        }
    }

    /**
     * The centre of the next place.
     *
     * @param random   the game's random numbers
     * @param width    width of the game area
     * @param height   height of the game area
     * @param extent   half of the space BlooBloop takes around his centre (half his box, plus the gauge)
     * @param previous centre of the previous place, or null for the first one (anywhere)
     * @return a centre inside the area (the middle of the area when it is too small for the box), at least
     *     {@link #minDistance} away from {@code previous} when such a place exists, otherwise the farthest place of
     *     the area
     */
    public static Spot next(RandomGenerator random, double width, double height, double extent, Spot previous) {
        double minX = extent;
        double maxX = width - extent;
        double minY = extent;
        double maxY = height - extent;
        if (minX > maxX) {
            minX = width / 2;
            maxX = minX;
        }
        if (minY > maxY) {
            minY = height / 2;
            maxY = minY;
        }
        if (previous == null) {
            return new Spot(between(random, minX, maxX), between(random, minY, maxY));
        }
        double wanted = minDistance(width, height);
        for (int i = 0; i < ATTEMPTS; i++) {
            Spot candidate = new Spot(between(random, minX, maxX), between(random, minY, maxY));
            if (candidate.distanceTo(previous) >= wanted) {
                return candidate;
            }
        }
        // Too little room for the wanted distance (huge mascot) or bad luck: the corner of the allowed rectangle
        // farthest from the previous place is the farthest place of all.
        return new Spot(previous.x() - minX > maxX - previous.x() ? minX : maxX,
            previous.y() - minY > maxY - previous.y() ? minY : maxY);
    }

    /** The wanted distance between two successive places: a third of the diagonal of the area. */
    public static double minDistance(double width, double height) {
        return Math.hypot(width, height) * MIN_DISTANCE_RATIO;
    }

    private static double between(RandomGenerator random, double min, double max) {
        return max > min ? min + random.nextDouble() * (max - min) : min;
    }
}
