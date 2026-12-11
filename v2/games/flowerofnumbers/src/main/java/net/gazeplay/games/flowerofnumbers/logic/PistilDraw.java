package net.gazeplay.games.flowerofnumbers.logic;

import java.util.random.RandomGenerator;

/** v1 {@code choosePistilValue}: a value from 1 to {@link Flower#NUMBER_LIMIT}, never the previous one. */
public final class PistilDraw {

    /** v1: the first previous value is that of an empty flower, 0. */
    private int previous;

    /** Next value of the pistil. */
    public int next(RandomGenerator random) {
        int value = previous;
        while (value == previous) {
            value = random.nextInt(Flower.NUMBER_LIMIT) + 1;
        }
        previous = value;
        return value;
    }
}
