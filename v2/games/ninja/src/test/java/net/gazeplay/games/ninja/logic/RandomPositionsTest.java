package net.gazeplay.games.ninja.logic;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;

class RandomPositionsTest {

    /** Returns the given doubles in order (x before y), as the v1 generator draws them. */
    private static RandomGenerator draws(double... values) {
        return new RandomGenerator() {
            private int index;

            @Override
            public long nextLong() {
                throw new UnsupportedOperationException();
            }

            @Override
            public double nextDouble() {
                return values[index++];
            }
        };
    }

    @Test
    void anywhereScalesTheDrawsToTheAreaMinusTheRadius() {
        Position position = RandomPositions.anywhere(1280, 800, 100, draws(0.5, 0.25));

        assertThat(position).isEqualTo(new Position(590, 175));
    }

    @Test
    void lowDrawsAreRaisedToTheMinimumAsInV1() {
        Position position = RandomPositions.anywhere(1280, 800, 100, draws(0.01, 0.0));

        assertThat(position).isEqualTo(new Position(100, 100));
    }

    @Test
    void boundedKeepsTheTargetInTheUpperPartWithATwoRadiusMargin() {
        SplittableRandom random = new SplittableRandom(3);
        for (int i = 0; i < 2000; i++) {
            Position position = RandomPositions.bounded(1280, 800, 100, 0, 1, 0, 0.8, random);
            assertThat(position.x()).isBetween(100.0, 1280 - 200.0);
            assertThat(position.y()).isBetween(100.0, 800 * 0.8 - 200);
        }
    }

    @Test
    void boundedUsesTheV1Formula() {
        Position position = RandomPositions.bounded(1000, 1000, 100, 0, 1, 0, 0.8, draws(0.5, 0.5));

        assertThat(position).isEqualTo(new Position(400, 300));
    }

    @Test
    void tooSmallAreaGivesTheMinimumWithoutDrawing() {
        Position position = RandomPositions.anywhere(100, 100, 100, draws());

        assertThat(position).isEqualTo(new Position(100, 100));
    }

    @Test
    void distanceIsEuclidean() {
        assertThat(new Position(0, 0).distanceTo(new Position(3, 4))).isEqualTo(5);
    }
}
