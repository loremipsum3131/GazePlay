package net.gazeplay.games.divisor.logic;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DivisionTest {

    /** Returns the given values in turn (doubles in [0, 1), ints as {@code nextInt}). */
    private static RandomGenerator fixed(double... values) {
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

            @Override
            public int nextInt(int bound) {
                return (int) values[index++];
            }
        };
    }

    @Test
    void theRadiusIsASixthOfTheSmallestSideDividedByTheLevel() {
        assertThat(Division.radius(0, 1920, 1080)).isEqualTo(180);
        assertThat(Division.radius(1, 1920, 1080)).isEqualTo(90);
        assertThat(Division.radius(3, 1920, 1080)).isEqualTo(45);
        assertThat(Division.radius(0, 600, 1200)).isEqualTo(100);
    }

    @Test
    void fifteenTargetsAreHitInAGame() {
        int targets = 0;
        int atLevel = 1;
        for (int level = 0; level <= Division.LAST_LEVEL; level++) {
            targets += atLevel;
            if (Division.splits(level)) {
                atLevel *= Division.CHILDREN;
            }
        }
        assertThat(targets).isEqualTo(Division.TOTAL_TARGETS).isEqualTo(15);
        assertThat(Division.splits(Division.LAST_LEVEL)).isFalse();
    }

    @Test
    void theFirstTargetIsPlacedWithTheV1Formula() {
        // max = 1000 - 110 = 890, 600 - 110 = 490.
        assertThat(Division.firstCentre(1000, 600, 100, fixed(0.5, 0.5))).containsExactly(445, 245);
        // Values below the margin are raised to it.
        assertThat(Division.firstCentre(1000, 600, 100, fixed(0.01, 0.0))).containsExactly(110, 110);
        // Area too small: the margin.
        assertThat(Division.firstCentre(100, 600, 100, fixed())).containsExactly(110, 110);
    }

    @Test
    void theFirstTargetStaysInTheArea() {
        RandomGenerator random = new SplittableRandom(3);
        for (int i = 0; i < 1000; i++) {
            double[] centre = Division.firstCentre(1280, 800, 133, random);
            assertThat(centre[0]).isBetween(143.0, 1280 - 143.0);
            assertThat(centre[1]).isBetween(143.0, 800 - 143.0);
        }
    }

    @Test
    void theSecondChildIsRaisedWhenTheFirstOverflowsTheBottom() {
        assertThat(Division.secondChildY(400, 50, 800)).isEqualTo(400);
        assertThat(Division.secondChildY(750, 50, 800)).isEqualTo(750);
        // v1: (int) height - (int) radius * 2.
        assertThat(Division.secondChildY(760.5, 50.7, 800.9)).isEqualTo(800 - 100);
    }

    @Test
    void aDirectionIsFourToSixPixelsEitherWay() {
        assertThat(Division.randomDirection(fixed(0, 0))).isEqualTo(4);
        assertThat(Division.randomDirection(fixed(2, 1))).isEqualTo(-6);
        RandomGenerator random = new SplittableRandom(7);
        for (int i = 0; i < 1000; i++) {
            assertThat(Math.abs(Division.randomDirection(random))).isBetween(4, 6);
        }
    }

    @Test
    void aTargetBouncesOnTheSides() {
        Bounce bounce = new Bounce(104, 300, -4, 5, 100, 1000, 600);
        bounce.tick();
        assertThat(bounce.x()).isEqualTo(100);
        assertThat(bounce.y()).isEqualTo(305);
        assertThat(bounce.dx()).isEqualTo(4);
        assertThat(bounce.dy()).isEqualTo(5);
        bounce.tick();
        assertThat(bounce.x()).isEqualTo(104);

        Bounce bottom = new Bounce(500, 497, 6, 6, 100, 1000, 600);
        bottom.tick();
        assertThat(bottom.dy()).isEqualTo(-6);
        assertThat(bottom.dx()).isEqualTo(6);
    }

    @Test
    void aTargetNeverLeavesTheAreaForLong() {
        Bounce bounce = new Bounce(500, 300, 6, -5, 100, 1000, 600);
        for (int i = 0; i < 10_000; i++) {
            bounce.tick();
            assertThat(bounce.x()).isBetween(100 - 6.0, 900 + 6.0);
            assertThat(bounce.y()).isBetween(100 - 5.0, 500 + 5.0);
        }
    }

    @Test
    void particlesLandAroundTheTargetWithTheV1Formula() {
        // range 1.5 x 40 = 60: offsets in [0, 120).
        assertThat(Fragments.destination(500, 300, 40, 1000, 600, fixed(0, 119)))
            .containsExactly(440, 359);
        // Capped at the right and bottom edges, minus the particle radius.
        assertThat(Fragments.destination(990, 590, 40, 1000, 600, fixed(119, 119)))
            .containsExactly(998, 598);
        RandomGenerator random = new SplittableRandom(11);
        for (int i = 0; i < 1000; i++) {
            double[] destination = Fragments.destination(500.5, 300.5, 40, 1000, 600, random);
            assertThat(destination[0]).isCloseTo(500, within(61.0));
            assertThat(destination[1]).isCloseTo(300, within(61.0));
        }
    }
}
