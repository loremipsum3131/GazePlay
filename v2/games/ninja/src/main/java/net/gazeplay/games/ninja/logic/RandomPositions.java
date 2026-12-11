package net.gazeplay.games.ninja.logic;

import java.util.random.RandomGenerator;

/**
 * Random positions with the exact v1 formulas ({@code components.RandomPositionGenerator}, which the v1 game
 * context provided). Kept as is, including the v1 quirk: a coordinate is drawn in {@code [0, max)} and raised to
 * the minimum when below it, so positions on the minimum are more frequent. Pure logic, unit-tested.
 */
public final class RandomPositions {

    private RandomPositions() {
    }

    /** v1 {@code newRandomPosition(radius)}: anywhere in the area, at least {@code radius} from the top-left. */
    public static Position anywhere(double width, double height, double radius, RandomGenerator random) {
        return create(radius, radius, width - radius, height - radius, random);
    }

    /** v1 {@code newRandomBoundedPosition(radius, ratioXLeft, ratioXRight, ratioYBottom, ratioYTop)}. */
    public static Position bounded(double width, double height, double radius, double ratioXLeft, double ratioXRight,
                                   double ratioYBottom, double ratioYTop, RandomGenerator random) {
        double minX = width * ratioXLeft + radius;
        double minY = height * ratioYBottom + radius;
        double maxX = width * ratioXRight - radius * 2;
        double maxY = height * ratioYTop - radius * 2;
        return create(minX, minY, maxX, maxY, random);
    }

    /** v1 {@code createPosition}: x is drawn before y. */
    static Position create(double minX, double minY, double maxX, double maxY, RandomGenerator random) {
        if (maxX > 0 && maxY > 0) {
            double x = random.nextDouble() * maxX;
            double y = random.nextDouble() * maxY;
            return new Position(Math.max(x, minX), Math.max(y, minY));
        }
        return new Position(minX, minY);
    }
}
