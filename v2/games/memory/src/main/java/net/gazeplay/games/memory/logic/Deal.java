package net.gazeplay.games.memory.logic;

import java.util.random.RandomGenerator;
import java.util.stream.IntStream;

/** Random draws of v1 {@code Memory}: pictures of the pairs and place of each card. */
public final class Deal {

    private Deal() {
    }

    /**
     * Pair of each card, line by line (v1 {@code Memory.getRandomValue}): for each card, a pair drawn at random
     * among those not yet used twice.
     *
     * @return {@code pairs * 2} pair numbers from 0 to {@code pairs - 1}, each present twice
     */
    public static int[] cards(RandomGenerator random, int pairs) {
        int[] used = new int[pairs];
        int[] cards = new int[pairs * 2];
        for (int i = 0; i < cards.length; i++) {
            int value;
            do {
                value = random.nextInt(pairs);
            } while (used[value] == 2);
            used[value]++;
            cards[i] = value;
        }
        return cards;
    }

    /**
     * {@code count} distinct indices below {@code available} (v1 {@code AbstractImageLibrary.collectRandom}: random
     * draws, duplicates skipped).
     */
    public static int[] distinct(RandomGenerator random, int count, int available) {
        if (count > available) {
            throw new IllegalArgumentException("Not enough distinct pictures: requested " + count
                + ", available " + available);
        }
        return IntStream.generate(() -> random.nextInt(available)).distinct().limit(count).toArray();
    }
}
