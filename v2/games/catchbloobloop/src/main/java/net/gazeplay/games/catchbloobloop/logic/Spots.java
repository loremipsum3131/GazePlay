package net.gazeplay.games.catchbloobloop.logic;

import java.util.ArrayList;
import java.util.List;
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
        return next(random, width, height, extent, previous, null);
    }

    /**
     * {@link #next(RandomGenerator, double, double, double, Spot)} keeping the space BlooBloop takes clear of
     * {@code reserved} (the application's Menu button), when possible.
     */
    public static Spot next(RandomGenerator random, double width, double height, double extent, Spot previous,
                            Hideouts.Box reserved) {
        return next(random, width, height, extent, previous, reserved, List.of());
    }

    /**
     * {@link #next(RandomGenerator, double, double, double, Spot)} keeping the space BlooBloop takes clear of
     * {@code reserved} (the Menu button) and, when there is room enough, of {@code covers} (the foreground elements,
     * so that he is seen whole); far from {@code previous} when possible.
     */
    public static Spot next(RandomGenerator random, double width, double height, double extent, Spot previous,
                            Hideouts.Box reserved, List<Hideouts.Box> covers) {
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
        double wanted = previous == null ? 0 : minDistance(width, height);
        List<Hideouts.Box> all = new ArrayList<>(covers);
        if (reserved != null) {
            all.add(reserved);
        }
        Spot farthestClear = null;
        Spot farthestBesideMenu = null;
        for (int i = 0; i < ATTEMPTS; i++) {
            Spot candidate = new Spot(between(random, minX, maxX), between(random, minY, maxY));
            boolean clearOfAll = clear(candidate, extent, all);
            if (clearOfAll && (previous == null || candidate.distanceTo(previous) >= wanted)) {
                return candidate;
            }
            if (clearOfAll && farther(candidate, farthestClear, previous)) {
                farthestClear = candidate;
            }
            if (clear(candidate, extent, reserved == null ? List.of() : List.of(reserved))
                && farther(candidate, farthestBesideMenu, previous)) {
                farthestBesideMenu = candidate;
            }
        }
        // Too little room for the wanted distance (huge mascot) or bad luck: the corner of the allowed rectangle
        // farthest from the previous place (and clear of everything) is the farthest place of all.
        Spot best = null;
        for (double x : new double[] {minX, maxX}) {
            for (double y : new double[] {minY, maxY}) {
                Spot corner = new Spot(x, y);
                if (clear(corner, extent, all) && farther(corner, best, previous)) {
                    best = corner;
                }
            }
        }
        if (best != null && (farthestClear == null || farther(best, farthestClear, previous))) {
            return best;
        }
        if (farthestClear != null) {
            return farthestClear;
        }
        // No room clear of the foreground: over an element (the game then draws him in front of the foreground).
        return farthestBesideMenu != null ? farthestBesideMenu : new Spot(minX, maxY);
    }

    private static boolean farther(Spot candidate, Spot best, Spot previous) {
        return best == null || previous == null || candidate.distanceTo(previous) > best.distanceTo(previous);
    }

    private static boolean clear(Spot centre, double extent, List<Hideouts.Box> reserved) {
        Hideouts.Box box = new Hideouts.Box(centre.x() - extent, centre.y() - extent, 2 * extent, 2 * extent);
        return reserved.stream().noneMatch(box::intersects);
    }

    /** The wanted distance between two successive places: a third of the diagonal of the area. */
    public static double minDistance(double width, double height) {
        return Math.hypot(width, height) * MIN_DISTANCE_RATIO;
    }

    private static double between(RandomGenerator random, double min, double max) {
        return max > min ? min + random.nextDouble() * (max - min) : min;
    }
}
