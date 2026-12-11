package net.gazeplay.games.magicpotions.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrewTest {

    @Test
    void theIngredientsAreTheV1Ones() {
        assertThat(PotionMix.RED.ingredients()).containsExactly(Primary.RED);
        assertThat(PotionMix.YELLOW.ingredients()).containsExactly(Primary.YELLOW);
        assertThat(PotionMix.BLUE.ingredients()).containsExactly(Primary.BLUE);
        assertThat(PotionMix.ORANGE.ingredients()).containsExactly(Primary.RED, Primary.YELLOW);
        assertThat(PotionMix.GREEN.ingredients()).containsExactly(Primary.YELLOW, Primary.BLUE);
        assertThat(PotionMix.PURPLE.ingredients()).containsExactly(Primary.RED, Primary.BLUE);
        assertThat(PotionMix.BLACK.ingredients()).containsExactly(Primary.RED, Primary.YELLOW, Primary.BLUE);
        for (PotionMix mix : PotionMix.values()) {
            assertThat(mix.hue().name()).isEqualTo(mix.name());
        }
    }

    @ParameterizedTest
    @EnumSource(PotionMix.class)
    void pouringTheIngredientsInAnyOrderMakesThePotion(PotionMix request) {
        for (List<Primary> order : permutations(request.ingredients())) {
            Brew brew = new Brew(request);
            for (int i = 0; i < order.size() - 1; i++) {
                assertThat(brew.pour(order.get(i))).isEqualTo(Brew.Outcome.MISSING);
                assertThat(brew.over()).isFalse();
            }
            assertThat(brew.pour(order.get(order.size() - 1))).isEqualTo(Brew.Outcome.MIXED);
            assertThat(brew.over()).isTrue();
            assertThat(brew.cauldron()).contains(request.hue());
        }
    }

    @ParameterizedTest
    @EnumSource(value = PotionMix.class, names = "BLACK", mode = EnumSource.Mode.EXCLUDE)
    void aColourOutsideTheRequestEndsTheRound(PotionMix request) {
        for (Primary colour : Primary.values()) {
            if (request.ingredients().contains(colour)) {
                continue;
            }
            Brew brew = new Brew(request);
            assertThat(brew.pour(colour)).isEqualTo(Brew.Outcome.WRONG);
            assertThat(brew.over()).isTrue();
            assertThat(brew.cauldron()).contains(colour.hue());
            assertThatThrownBy(() -> brew.pour(request.ingredients().get(0))).isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void aWrongSecondColourEndsTheRoundAfterARightOne() {
        Brew brew = new Brew(PotionMix.ORANGE);
        assertThat(brew.pour(Primary.RED)).isEqualTo(Brew.Outcome.MISSING);
        assertThat(brew.cauldron()).contains(Hue.RED);
        assertThat(brew.pour(Primary.BLUE)).isEqualTo(Brew.Outcome.WRONG);
        assertThat(brew.mixture()).containsExactly(Primary.RED, Primary.BLUE);
        // v1: with a two-colour request, two colours show the requested colour (the cauldron is then removed).
        assertThat(brew.cauldron()).contains(Hue.ORANGE);
    }

    @Test
    void twoColoursOfABlackRequestShowTheirMix() {
        assertThat(cauldronAfter(PotionMix.BLACK, Primary.RED, Primary.YELLOW)).isEqualTo(Hue.ORANGE);
        assertThat(cauldronAfter(PotionMix.BLACK, Primary.YELLOW, Primary.RED)).isEqualTo(Hue.ORANGE);
        assertThat(cauldronAfter(PotionMix.BLACK, Primary.BLUE, Primary.YELLOW)).isEqualTo(Hue.GREEN);
        assertThat(cauldronAfter(PotionMix.BLACK, Primary.YELLOW, Primary.BLUE)).isEqualTo(Hue.GREEN);
        assertThat(cauldronAfter(PotionMix.BLACK, Primary.RED, Primary.BLUE)).isEqualTo(Hue.PURPLE);
        assertThat(cauldronAfter(PotionMix.BLACK, Primary.BLUE, Primary.RED)).isEqualTo(Hue.PURPLE);
        assertThat(cauldronAfter(PotionMix.BLACK, Primary.BLUE, Primary.RED, Primary.YELLOW)).isEqualTo(Hue.BLACK);
    }

    @Test
    void theCauldronStartsWhite() {
        assertThat(new Brew(PotionMix.GREEN).cauldron()).contains(Hue.WHITE);
        assertThat(new Brew(PotionMix.GREEN).mixture()).isEmpty();
    }

    @Test
    void theRequestIsOneDrawInTheV1Order() {
        PotionMix[] expected = {PotionMix.RED, PotionMix.YELLOW, PotionMix.BLUE, PotionMix.ORANGE, PotionMix.GREEN,
            PotionMix.PURPLE, PotionMix.BLACK};
        for (int i = 0; i < expected.length; i++) {
            ScriptedRandom random = new ScriptedRandom(i);
            assertThat(PotionMix.random(random)).isEqualTo(expected[i]);
            assertThat(random.exhausted()).isTrue();
        }
    }

    private static Hue cauldronAfter(PotionMix request, Primary... pours) {
        Brew brew = new Brew(request);
        for (Primary pour : pours) {
            brew.pour(pour);
        }
        return brew.cauldron().orElseThrow();
    }

    private static List<List<Primary>> permutations(List<Primary> items) {
        if (items.size() <= 1) {
            return List.of(items);
        }
        List<List<Primary>> all = new ArrayList<>();
        for (Primary first : items) {
            List<Primary> rest = new ArrayList<>(items);
            rest.remove(first);
            for (List<Primary> tail : permutations(rest)) {
                List<Primary> order = new ArrayList<>();
                order.add(first);
                order.addAll(tail);
                all.add(order);
            }
        }
        return all;
    }
}
