package net.gazeplay.games.bubbles.logic;

import net.gazeplay.games.bubbles.BubblesVariant;

import java.util.random.RandomGenerator;

/**
 * Size, trajectory and speed of a bubble, with the exact v1 formulas ({@code bubbles.Target}). Pure logic:
 * no JavaFX, unit-tested. Positions are the top-left corner of the bubble's 2r x 2r square.
 *
 * @param radius     bubble radius
 * @param startX     start position, horizontal
 * @param startY     start position, vertical
 * @param endX       end position, horizontal (equal to startX when the bubble does not move horizontally)
 * @param endY       end position, vertical (equal to startY when the bubble does not move vertically)
 * @param durationMs travel time; 0 for fixed bubbles
 */
public record BubbleMotion(double radius, double startX, double startY, double endX, double endY, double durationMs) {

    private static final int MIN_TIME_SECONDS = 4;
    private static final int MAX_TIME_SECONDS = 7;

    /** Whether the bubble moves (every variant but {@link BubblesVariant#FIX}). */
    public boolean moves() {
        return durationMs > 0;
    }

    /** Next motion of a bubble in an area of {@code width} x {@code height}. */
    public static BubbleMotion next(BubblesVariant variant, double width, double height, double animationSpeedRatio,
                                    RandomGenerator random) {
        // v1 draws the duration before the radius: same order to keep replays comparable.
        double durationMs = ((MAX_TIME_SECONDS - MIN_TIME_SECONDS) * random.nextDouble() + MIN_TIME_SECONDS) * 1000
            / animationSpeedRatio;
        double radius = radius(width, height, random);
        return switch (variant) {
            case TOP -> {
                double x = (width - 2 * radius) * random.nextDouble();
                yield new BubbleMotion(radius, x, height, x, -2 * radius, durationMs);
            }
            case BOTTOM -> {
                double x = (width - 2 * radius) * random.nextDouble();
                yield new BubbleMotion(radius, x, -2 * radius, x, height + radius, durationMs);
            }
            case RIGHT -> {
                double y = (height - 2 * radius) * random.nextDouble();
                yield new BubbleMotion(radius, -2 * radius, y, width + 2 * radius, y, durationMs);
            }
            case LEFT -> {
                double y = (height - 2 * radius) * random.nextDouble();
                yield new BubbleMotion(radius, width, y, -2 * radius, y, durationMs);
            }
            case FIX -> {
                double x = radius + (width - 2 * radius) * random.nextDouble();
                double y = radius + (height - 2 * radius) * random.nextDouble();
                yield new BubbleMotion(radius, x, y, x, y, 0);
            }
        };
    }

    /** Radius between 1/30 and 1/12 of the smallest side of the area. */
    static double radius(double width, double height, RandomGenerator random) {
        double maxRadius = Math.min(width / 12, height / 12);
        double minRadius = Math.min(height / 30, width / 30);
        return (maxRadius - minRadius) * random.nextDouble() + minRadius;
    }
}
