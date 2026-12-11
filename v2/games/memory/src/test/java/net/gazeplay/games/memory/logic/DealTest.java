package net.gazeplay.games.memory.logic;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DealTest {

    @Test
    void eachPairIsDealtTwice() {
        RandomGenerator random = new SplittableRandom(7);
        for (int pairs = 1; pairs <= 11; pairs++) {
            int[] cards = Deal.cards(random, pairs);
            assertThat(cards).hasSize(2 * pairs);
            for (int pair = 0; pair < pairs; pair++) {
                int value = pair;
                assertThat(Arrays.stream(cards).filter(card -> card == value).count()).isEqualTo(2);
            }
        }
    }

    @Test
    void aPairAlreadyDealtTwiceIsDrawnAgain() {
        // v1 getRandomValue: 0, 0, then 0 again (refused), 1, 1.
        int[] cards = Deal.cards(new ScriptedRandom(0, 0, 0, 1, 1), 2);
        assertThat(cards).containsExactly(0, 0, 1, 1);
    }

    @Test
    void distinctPicturesAreDrawnWithoutRepetition() {
        int[] picked = Deal.distinct(new ScriptedRandom(3, 3, 1, 3, 0), 3, 4);
        assertThat(picked).containsExactly(3, 1, 0);
        assertThat(Deal.distinct(new SplittableRandom(1), 10, 10)).containsExactlyInAnyOrder(0, 1, 2, 3, 4, 5, 6, 7, 8, 9);
        assertThatThrownBy(() -> Deal.distinct(new SplittableRandom(1), 11, 10))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
