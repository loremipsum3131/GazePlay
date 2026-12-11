package net.gazeplay.games.flowerofnumbers.logic;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PistilDrawTest {

    @Test
    void drawsEveryNumberFromOneToTwentyNeverTwiceInARow() {
        PistilDraw draw = new PistilDraw();
        Random random = new Random(7);
        Set<Integer> seen = new HashSet<>();
        int previous = 0;
        for (int i = 0; i < 2000; i++) {
            int value = draw.next(random);
            assertThat(value).isBetween(1, Flower.NUMBER_LIMIT).isNotEqualTo(previous);
            seen.add(value);
            previous = value;
        }

        assertThat(seen).hasSize(Flower.NUMBER_LIMIT);
    }

    @Test
    void isReplayableFromTheSeed() {
        PistilDraw first = new PistilDraw();
        PistilDraw second = new PistilDraw();
        Random a = new Random(42);
        Random b = new Random(42);
        for (int i = 0; i < 50; i++) {
            assertThat(first.next(a)).isEqualTo(second.next(b));
        }
    }
}
