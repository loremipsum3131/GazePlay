package net.gazeplay.games.divisor.logic;

import java.util.random.RandomGenerator;

/**
 * Explosion of a hit target (v1 {@code Target.explodeAnimation}): {@link #COUNT} small particles fly from its
 * centre to random points of a square of half side 1.5 radius, then fade out.
 */
public final class Fragments {

    /** Number of particles. */
    public static final int COUNT = 30;
    /** Radius of a particle. */
    public static final double PARTICLE_RADIUS = 2;
    /** Half side of the destination square, in target radii. */
    static final double RANGE = 1.5;

    private Fragments() {
    }

    /**
     * Destination of a particle, as {@code {x, y}}: exact v1 formula ({@code randomPosWithRange}): an integer
     * offset in {@code [0, 2 * range)} from the top-left corner of the square, capped at the right and bottom
     * edges of the area, truncated to integers. Draws two numbers (x, then y).
     */
    public static double[] destination(double x, double y, double targetRadius, double width, double height,
                                       RandomGenerator random) {
        double range = targetRadius * RANGE;
        double minX = x - range;
        double minY = y - range;
        double maxX = x + range;
        double maxY = y + range;
        double destinationX = nextInt(random, (int) (maxX - minX)) + minX;
        double destinationY = nextInt(random, (int) (maxY - minY)) + minY;
        if (destinationX > width) {
            destinationX = width - PARTICLE_RADIUS;
        }
        if (destinationY > height) {
            destinationY = height - PARTICLE_RADIUS;
        }
        return new double[] {(int) destinationX, (int) destinationY};
    }

    /** v1 {@code ReplayablePseudoRandom.nextInt}: 0 for an empty range instead of an exception. */
    private static int nextInt(RandomGenerator random, int bound) {
        return bound > 0 ? random.nextInt(bound) : 0;
    }
}
