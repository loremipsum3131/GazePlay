package net.gazeplay.games.cups.logic;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.random.RandomGenerator;

/** Returns the given values to {@code nextInt(bound)}, checking each is below its bound. */
final class ScriptedRandom implements RandomGenerator {

    private final Deque<Integer> values = new ArrayDeque<>();
    private int draws;

    ScriptedRandom(int... values) {
        for (int value : values) {
            this.values.add(value);
        }
    }

    @Override
    public int nextInt(int bound) {
        Integer value = values.poll();
        if (value == null) {
            throw new IllegalStateException("No more scripted draws after " + draws);
        }
        if (value < 0 || value >= bound) {
            throw new IllegalStateException("Draw " + draws + ": " + value + " is not below " + bound);
        }
        draws++;
        return value;
    }

    @Override
    public long nextLong() {
        throw new UnsupportedOperationException("Only nextInt(bound) is scripted");
    }

    boolean exhausted() {
        return values.isEmpty();
    }
}
