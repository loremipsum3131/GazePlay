package net.gazeplay.games.order.logic;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Where a target appears: exact v1 formula ({@code Target.getInitialPosition}, with
 * {@code RandomPositionGenerator.newRandomPosition(100)}): a random point of the area, at least 100 px from its
 * left and top sides, drawn again while it is closer than 1.5 radius to a target already placed.
 */
public final class TargetPlacement {

    /** v1 margin given to {@code newRandomPosition}. */
    static final double MARGIN = 100;
    /** v1 minimum distance between two targets, in radii. */
    static final double SPACING = 1.5;
    /**
     * Safety net absent from v1, which drew forever: after this many draws, the last one is kept. Not reached on
     * a real screen (at most 7 targets of radius width / 18).
     */
    static final int MAX_DRAWS = 10_000;

    private TargetPlacement() {
    }

    /** v1 radius of the targets for an area of width {@code width}. */
    public static double radius(double width) {
        return width / 18;
    }

    /** Centre of the next target, as {@code {x, y}}, away from the centres in {@code placed}. */
    public static double[] nextCentre(double width, double height, double radius, List<double[]> placed,
                                      RandomGenerator random) {
        double[] centre = draw(width, height, random);
        for (int draws = 1; draws < MAX_DRAWS && tooClose(centre, placed, radius); draws++) {
            centre = draw(width, height, random);
        }
        return centre;
    }

    /** v1 {@code createPosition(100, 100, width - 100, height - 100)}. */
    private static double[] draw(double width, double height, RandomGenerator random) {
        double maxX = width - MARGIN;
        double maxY = height - MARGIN;
        if (maxX > 0 && maxY > 0) {
            double x = Math.max(random.nextDouble(maxX), MARGIN);
            double y = Math.max(random.nextDouble(maxY), MARGIN);
            return new double[] {x, y};
        }
        return new double[] {MARGIN, MARGIN};
    }

    private static boolean tooClose(double[] centre, List<double[]> placed, double radius) {
        for (double[] other : placed) {
            if (Math.hypot(centre[0] - other[0], centre[1] - other[1]) < radius * SPACING) {
                return true;
            }
        }
        return false;
    }
}
