package net.gazeplay.games.race.logic;

import org.junit.jupiter.api.Test;

import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RaceRulesTest {

    @Test
    void everySecondFlyMakesTheFrogJumpAnd18JumpsWin() {
        RaceRules rules = new RaceRules();
        assertThat(rules.caught()).isEqualTo(RaceRules.Catch.SCORE);
        assertThat(rules.caught()).isEqualTo(RaceRules.Catch.JUMP);
        assertThat(rules.jumps()).isEqualTo(1);
        for (int i = 0; i < 32; i++) {
            assertThat(rules.caught()).isNotEqualTo(RaceRules.Catch.WIN);
        }
        assertThat(rules.score()).isEqualTo(34);
        assertThat(rules.caught()).isEqualTo(RaceRules.Catch.SCORE);
        assertThat(rules.caught()).isEqualTo(RaceRules.Catch.WIN);
        rules.restart();
        assertThat(rules.score()).isZero();
        assertThat(rules.jumps()).isZero();
    }

    @Test
    void fliesStartHighAndFlyToTheV1EndPoints() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (int i = 0; i < 500; i++) {
            double[] start = RaceRules.flyStart(random, 1000, 800);
            assertThat(start[0]).isBetween(0.0, 900.0);
            assertThat(start[1]).isBetween(80.0, 280.0);
            double[] flight = RaceRules.flight(random, 1000, 800, start[0], start[1]);
            assertThat(flight[0]).isBetween(4000.0, 7000.0);
            int index = (int) flight[3];
            double[] end = RaceRules.endPoint(index, 1000, 800);
            assertThat(flight[1]).isCloseTo(end[0] - start[0], within(1e-9));
            assertThat(flight[2]).isCloseTo((end[1] - start[1]) / 4, within(1e-9));
        }
        assertThat(RaceRules.endPoint(7, 1000, 800)).containsExactly(960, 800);
        assertThat(RaceRules.endPoint(0, 1000, 800)).containsExactly(0, 0);
    }

    @Test
    void opponentsRunFor15To30Seconds() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (int i = 0; i < 100; i++) {
            assertThat(RaceRules.opponentMillis(random)).isBetween(15000.0, 30000.0);
        }
    }

    @Test
    void theHandPointsUpwardsInTheMiddle() {
        assertThat(RaceRules.handAngle(500, 0, 1000, 800)).isEqualTo(0);
        assertThat(RaceRules.handAngle(0, 800, 1000, 800)).isEqualTo(270);
    }
}
