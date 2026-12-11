package net.gazeplay.games.rushhour.logic;

import java.util.List;

/**
 * A level: its cars in v1 order. The first one is the red car (the taxi) to get out of the garage (v1
 * {@code toWin}).
 *
 * @param cars the cars, the taxi first
 */
public record Level(List<CarSpec> cars) {

    /** Index of the taxi in {@link #cars()}. */
    public static final int TAXI = 0;

    public Level {
        cars = List.copyOf(cars);
        if (cars.isEmpty()) {
            throw new IllegalArgumentException("A level needs at least the taxi");
        }
    }
}
