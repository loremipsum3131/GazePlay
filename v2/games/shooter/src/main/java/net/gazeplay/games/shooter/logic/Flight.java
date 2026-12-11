package net.gazeplay.games.shooter.logic;

import java.util.random.RandomGenerator;

/**
 * v1 {@code moveTarget}: a target leaves the cage towards one of eight points of the border of the area (the four
 * corners and the middles of the four sides), growing and changing colour on the way.
 *
 * @param durationMillis duration of the flight, between 4 and 7 s (at animation speed 1)
 * @param exitX          horizontal coordinate of the destination
 * @param exitY          vertical coordinate of the destination
 */
public record Flight(double durationMillis, double exitX, double exitY) {

    /** v1 {@code MIN_TIME_LENGTH}, in seconds. */
    public static final int MIN_SECONDS = 4;
    /** v1 {@code MAX_TIME_LENGTH}, in seconds. */
    public static final int MAX_SECONDS = 7;
    /** v1: the target grows by this factor (scale 1 to 11) during its flight. */
    public static final double GROWTH = 10;

    /** Draws a flight with the v1 draws, in v1 order: {@code nextDouble()} (duration), then {@code nextInt(8)}. */
    public static Flight draw(RandomGenerator random, double width, double height) {
        double duration = ((MAX_SECONDS - MIN_SECONDS) * random.nextDouble() + MIN_SECONDS) * 1000;
        int exit = random.nextInt(8);
        return new Flight(duration, exitX(exit, width), exitY(exit, height));
    }

    /** v1 {@code getRandomPoint}: horizontal coordinate of destination {@code index} (0..7). */
    static double exitX(int index, double width) {
        return switch (index) {
            case 3, 4 -> width / 2;
            case 5, 6, 7 -> width;
            default -> 0;
        };
    }

    /** v1 {@code getRandomPoint}: vertical coordinate of destination {@code index} (0..7). */
    static double exitY(int index, double height) {
        return switch (index) {
            case 1, 6 -> height / 2;
            case 2, 4, 7 -> height;
            default -> 0;
        };
    }
}
