package net.gazeplay.games.cakes.logic;

import org.junit.jupiter.api.Test;

import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;

class CakeRulesTest {

    @Test
    void oneFloorIsWonWithItsFourLayers() {
        CakeRules rules = new CakeRules(true);
        rules.clearLayers();
        rules.newModel(RandomGenerator.of("L64X128MixRandom"));
        for (int layer = 0; layer < 4; layer++) {
            assertThat(rules.model(0, layer)).isBetween(1, CakeRules.choices(layer));
            assertThat(rules.model(1, layer)).isZero();
        }
        assertThat(rules.check(0)).isEqualTo(new CakeRules.Check(false, false));
        for (int layer = 0; layer < 3; layer++) {
            rules.set(0, layer, rules.model(0, layer));
        }
        assertThat(rules.check(0).win()).isFalse();
        assertThat(rules.goodAnswers()).isEqualTo(3);
        rules.set(0, 3, rules.model(0, 3));
        assertThat(rules.check(0)).isEqualTo(new CakeRules.Check(true, true));
        // v1 counted the decoration of the top floor only (floor 2): 3 good answers.
        assertThat(rules.goodAnswers()).isEqualTo(3);
    }

    @Test
    void threeFloorsAreWonFloorByFloor() {
        CakeRules rules = new CakeRules(false);
        rules.clearLayers();
        rules.newModel(RandomGenerator.of("L64X128MixRandom"));
        assertThat(rules.model(0, 3)).isZero();
        assertThat(rules.model(2, 3)).isBetween(1, 2);
        for (int layer = 0; layer < 3; layer++) {
            rules.set(0, layer, rules.model(0, layer));
        }
        assertThat(rules.check(0)).isEqualTo(new CakeRules.Check(false, true));
        assertThat(rules.check(1)).isEqualTo(new CakeRules.Check(false, false));
        // A decoration on a lower floor is not compared.
        rules.set(0, 3, 2);
        assertThat(rules.check(0).currentOk()).isTrue();
        for (int floor = 1; floor < 3; floor++) {
            for (int layer = 0; layer < 3; layer++) {
                rules.set(floor, layer, rules.model(floor, layer));
            }
        }
        assertThat(rules.check(2)).isEqualTo(new CakeRules.Check(false, false));
        rules.set(2, 3, rules.model(2, 3));
        assertThat(rules.check(2)).isEqualTo(new CakeRules.Check(true, true));
        assertThat(rules.goodAnswers()).isEqualTo(10);
    }

    @Test
    void aNewRoundForgetsTheLayers() {
        CakeRules rules = new CakeRules(false);
        rules.clearLayers();
        rules.set(1, 2, 3);
        rules.clearLayers();
        assertThat(rules.layer(1, 2)).isEqualTo(-1);
        assertThat(rules.goodAnswers()).isZero();
    }
}
