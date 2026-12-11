package net.gazeplay.games.divisor.logic;

import java.util.random.RandomGenerator;

/**
 * Rules of Divisor (v1 {@code Divisor} and {@code Target}): a target hit at level {@code l < LAST_LEVEL} splits
 * into two targets of level {@code l + 1}, each smaller; a target of the last level just disappears. The game is
 * won when all {@link #TOTAL_TARGETS} targets have been hit. Formulas copied from v1, quirks included.
 */
public final class Division {

    /** v1 {@code difficulty}: level of the smallest targets (levels 0 to 3). */
    public static final int LAST_LEVEL = 3;
    /** v1 {@code incrementNumberOfGoalsToReach(15)}: 1 + 2 + 4 + 8 targets. */
    public static final int TOTAL_TARGETS = 15;
    /** Targets created when one is hit (v1 {@code createChildren}). */
    public static final int CHILDREN = 2;
    /** v1: margin added to the radius when placing the first target ({@code newRandomPosition(radius + 10)}). */
    static final double START_MARGIN = 10;

    private Division() {
    }

    /** Radius of a target of {@code level} (v1: a sixth of the smallest side, divided by {@code level + 1}). */
    public static double radius(int level, double width, double height) {
        return Math.min(width / 6 / (level + 1), height / 6 / (level + 1));
    }

    /** Whether a target of {@code level} splits when hit (v1 {@code level < difficulty}). */
    public static boolean splits(int level) {
        return level < LAST_LEVEL;
    }

    /**
     * Centre of the first target, as {@code {x, y}}: exact v1 formula ({@code RandomPositionGenerator
     * .newRandomPosition(radius + 10)} then {@code createPosition}). The random value is drawn in
     * {@code [0, max)} and raised to the margin when below it, so the left and top edges are more frequent.
     */
    public static double[] firstCentre(double width, double height, double radius, RandomGenerator random) {
        double margin = radius + START_MARGIN;
        double maxX = width - margin;
        double maxY = height - margin;
        if (maxX > 0 && maxY > 0) {
            double x = Math.max(random.nextDouble() * maxX, margin);
            double y = Math.max(random.nextDouble() * maxY, margin);
            return new double[] {x, y};
        }
        return new double[] {margin, margin};
    }

    /**
     * Vertical centre of the second child (v1 {@code createChildren}): both children start where their parent
     * was hit, except that the second one is raised to {@code (int) height - 2 * (int) radius} when the first one
     * overflows the bottom edge.
     *
     * @param y           where the parent was hit
     * @param childRadius radius of the children
     */
    public static double secondChildY(double y, double childRadius, double height) {
        if (y + childRadius > (int) height) {
            return (int) height - ((int) childRadius) * 2;
        }
        return y;
    }

    /**
     * One coordinate of the step of a new target, in pixels per tick (v1 {@code randomDirection}): 4 to 6, in
     * either direction. Draws two numbers, in the v1 order.
     */
    public static int randomDirection(RandomGenerator random) {
        int step = random.nextInt(3) + 4;
        if (random.nextInt(2) >= 1) {
            step = -step;
        }
        return step;
    }
}
