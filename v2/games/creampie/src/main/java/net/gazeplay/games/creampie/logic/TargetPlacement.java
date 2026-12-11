package net.gazeplay.games.creampie.logic;

import java.util.random.RandomGenerator;

/**
 * Where the next target appears: exact v1 formula ({@code RandomPositionGenerator.newRandomBoundedPositionCreamPie}
 * with ratios 0..1 horizontally and 0..0.8 vertically, so that the target never covers the hand at the bottom).
 * Kept as is, including its v1 quirk: the random range starts at the margin and is then capped, so positions
 * near the right and bottom limits are more frequent.
 */
public final class TargetPlacement {

    /** Margin factor of v1: the target grows to 1.6 times its radius when hit. */
    static final double GROWTH = 1.6;
    private static final double MAX_HEIGHT_RATIO = 0.8;

    private TargetPlacement() {
    }

    /** Centre of the next target, as {@code {x, y}}, for an area of {@code width} x {@code height}. */
    public static double[] nextCentre(double width, double height, double radius, RandomGenerator random) {
        double minX = radius * GROWTH;
        double minY = radius * GROWTH;
        double maxX = width - radius * GROWTH;
        double maxY = height * MAX_HEIGHT_RATIO - radius * GROWTH;
        if (maxX > 0 && maxY > 0) {
            double x = Math.min(random.nextDouble() * maxX + minX, maxX);
            double y = Math.min(random.nextDouble() * maxY + minY, maxY);
            return new double[] {x, y};
        }
        return new double[] {minX, minY};
    }
}
