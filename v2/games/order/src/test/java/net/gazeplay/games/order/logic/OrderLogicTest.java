package net.gazeplay.games.order.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderLogicTest {

    @Test
    void targetsInTheirOrderWinTheRound() {
        OrderRound round = new OrderRound(3);
        assertThat(round.select(1)).isEqualTo(new OrderRound.Outcome(true, false));
        assertThat(round.select(2)).isEqualTo(new OrderRound.Outcome(true, false));
        assertThat(round.select(3)).isEqualTo(new OrderRound.Outcome(true, true));
    }

    @Test
    void aTargetOutOfOrderIsWrong() {
        OrderRound round = new OrderRound(5);
        assertThat(round.select(1).correct()).isTrue();
        assertThat(round.select(3)).isEqualTo(new OrderRound.Outcome(false, false));
    }

    @Test
    void aRoundNeedsTargets() {
        assertThatThrownBy(() -> new OrderRound(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theRadiusIsAnEighteenthOfTheWidth() {
        assertThat(TargetPlacement.radius(1800)).isEqualTo(100);
    }

    @Test
    void targetsStayInsideTheV1BoundsAndApart() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (int game = 0; game < 200; game++) {
            List<double[]> placed = new ArrayList<>();
            double radius = TargetPlacement.radius(1280);
            for (int i = 0; i < 7; i++) {
                double[] centre = TargetPlacement.nextCentre(1280, 800, radius, placed, random);
                assertThat(centre[0]).isBetween(100.0, 1180.0);
                assertThat(centre[1]).isBetween(100.0, 700.0);
                for (double[] other : placed) {
                    assertThat(Math.hypot(centre[0] - other[0], centre[1] - other[1])).isGreaterThanOrEqualTo(
                        radius * 1.5);
                }
                placed.add(centre);
            }
        }
    }

    @Test
    void drawsBelowTheMarginAreRaisedToIt() {
        // v1 createPosition: nextDouble(width - 100), then at least 100.
        RandomGenerator zero = new FixedRandom(0);
        assertThat(TargetPlacement.nextCentre(1280, 800, 50, List.of(), zero)).containsExactly(100, 100);
        RandomGenerator half = new FixedRandom(0.5);
        assertThat(TargetPlacement.nextCentre(1280, 800, 50, List.of(), half)).containsExactly(590, 350);
    }

    @Test
    void aTooSmallAreaGivesTheMarginPoint() {
        assertThat(TargetPlacement.nextCentre(80, 800, 5, List.of(), new FixedRandom(0.5)))
            .containsExactly(100, 100);
    }

    @Test
    void anImpossiblePlacementEndsAfterTheSafetyNet() {
        List<double[]> placed = List.<double[]>of(new double[] {100, 100});
        assertThat(TargetPlacement.nextCentre(80, 80, 100, placed, new FixedRandom(0.5))).containsExactly(100, 100);
    }

    /** Always draws the same fraction of the bound. */
    private record FixedRandom(double fraction) implements RandomGenerator {
        @Override
        public long nextLong() {
            return 0;
        }

        @Override
        public double nextDouble(double bound) {
            return fraction * bound;
        }
    }
}
