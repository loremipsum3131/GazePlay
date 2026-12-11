package net.gazeplay.games.shooter.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class ShooterLogicTest {

    /** Replays the given draws in order and records which kind of draw was made. */
    private static final class Draws implements RandomGenerator {
        private final Deque<Object> values;
        private final StringBuilder calls = new StringBuilder();

        private Draws(Object... values) {
            this.values = new ArrayDeque<>(List.of(values));
        }

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }

        @Override
        public double nextDouble() {
            calls.append('d');
            return (Double) values.pop();
        }

        @Override
        public int nextInt(int bound) {
            calls.append('i').append(bound);
            return (Integer) values.pop();
        }
    }

    @Test
    void theScoreShownIsTheScoreBeforeTheShotAsInV1() {
        Scoreboard scoreboard = new Scoreboard();

        assertThat(scoreboard.initial()).isZero();
        assertThat(scoreboard.shoot()).isZero();
        assertThat(scoreboard.shoot()).isEqualTo(1);
        assertThat(scoreboard.shoot()).isEqualTo(2);
    }

    @Test
    void scoreTexts() {
        assertThat(Theme.BIBOULES.scoreText("11 December 2026 ", "Score", 3)).isEqualTo("11 December 2026 \n\tScore:3");
        assertThat(Theme.ROBOTS.scoreText("11 December 2026 ", "Score", 3)).isEqualTo("3");
    }

    @Test
    void themeConstantsAreThoseOfV1() {
        assertThat(Theme.BIBOULES.dropOffset(800)).isEqualTo(-160);
        assertThat(Theme.ROBOTS.dropOffset(800)).isEqualTo(160);
        assertThat(Theme.BIBOULES.slideOffset(1280)).isEqualTo(512);
        assertThat(Theme.ROBOTS.slideOffset(1200)).isEqualTo(400);
        assertThat(Theme.BIBOULES.handY(800)).isEqualTo(400);
        assertThat(Theme.ROBOTS.handY(850)).isEqualTo(500);
        assertThat(Theme.BIBOULES.cageHeightDivisor()).isEqualTo(6.5);
        assertThat(Theme.ROBOTS.cageHeightDivisor()).isEqualTo(8.5);
        assertThat(Theme.BIBOULES.dated()).isTrue();
        assertThat(Theme.ROBOTS.dated()).isFalse();
    }

    @Test
    void theHandPointsWithTheV1Formula() {
        // Straight above the bottom centre: atan2(0, h) = 0, shifted by 360 as in v1.
        assertThat(Aim.angle(640, 400, 1280, 800)).isEqualTo(360);
        // Left of the centre: negative angle, unchanged.
        assertThat(Aim.angle(0, 800, 1280, 800)).isCloseTo(-90, within(1e-4));
        assertThat(Aim.angle(1280, 800, 1280, 800)).isCloseTo(450, within(1e-4));
        assertThat(Aim.angle(1040, 400, 1280, 800)).isCloseTo(360 + 45, within(1e-4));
    }

    @Test
    void cageMovesFollowTheV1Draw() {
        assertThat(CageMove.of(0)).isEqualTo(new CageMove(true, false));
        assertThat(CageMove.of(1)).isEqualTo(new CageMove(false, true));
        assertThat(CageMove.of(2)).isEqualTo(new CageMove(true, true));
        assertThatThrownBy(() -> CageMove.of(3)).isInstanceOf(IllegalArgumentException.class);

        Draws draws = new Draws(2);
        assertThat(CageMove.draw(draws)).isEqualTo(new CageMove(true, true));
        assertThat(draws.calls).hasToString("i3");
    }

    @Test
    void theCageSlidesAwayFromTheLeftThenBack() {
        assertThat(CageMove.slideTarget(Theme.BIBOULES, true, 1280)).isEqualTo(512);
        assertThat(CageMove.slideTarget(Theme.BIBOULES, false, 1280)).isZero();
        assertThat(CageMove.slideTarget(Theme.ROBOTS, true, 1200)).isEqualTo(400);
    }

    @Test
    void aFlightDrawsItsDurationThenItsDestination() {
        Draws draws = new Draws(0.5, 7);
        Flight flight = Flight.draw(draws, 1280, 800);

        assertThat(draws.calls).hasToString("di8");
        assertThat(flight.durationMillis()).isEqualTo(5500);
        assertThat(flight.exitX()).isEqualTo(1280);
        assertThat(flight.exitY()).isEqualTo(800);

        assertThat(Flight.draw(new Draws(0.0, 0), 1280, 800).durationMillis()).isEqualTo(4000);
    }

    @Test
    void theEightDestinationsAreThoseOfV1() {
        double[][] expected = {
            {0, 0}, {0, 400}, {0, 800}, {640, 0}, {640, 800}, {1280, 0}, {1280, 400}, {1280, 800}};
        for (int i = 0; i < 8; i++) {
            assertThat(new double[] {Flight.exitX(i, 1280), Flight.exitY(i, 800)}).as("exit %d", i)
                .containsExactly(expected[i]);
        }
    }
}
