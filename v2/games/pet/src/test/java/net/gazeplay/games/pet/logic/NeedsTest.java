package net.gazeplay.games.pet.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NeedsTest {

    @Test
    void aBarLosesOneSegmentAtATimeDownToEmpty() {
        Needs needs = new Needs();
        assertThat(needs.level(Needs.WASH)).isEqualTo(18);
        for (int expected = 17; expected >= -1; expected--) {
            assertThat(needs.next(Needs.WASH)).isEqualTo(expected);
        }
        assertThat(needs.level(Needs.FOOD)).isEqualTo(18);
    }

    @Test
    void aFullBarIsNotRefilled() {
        assertThat(new Needs().refill(Needs.PLAY)).isNull();
    }

    @Test
    void aNearlyFullBarGetsOneSegment() {
        Needs needs = new Needs();
        needs.next(Needs.FOOD);

        Needs.Refill refill = needs.refill(Needs.FOOD);

        assertThat(refill.fading()).isEqualTo(17);
        assertThat(refill.recolored()).containsExactly(17, 16);
        assertThat(refill.resumed()).isTrue();
        assertThat(needs.level(Needs.FOOD)).isEqualTo(17);
    }

    @Test
    void foodGetsThreeSegmentsTheOthersTwo() {
        Needs needs = new Needs();
        for (int bar = 0; bar < 3; bar++) {
            for (int i = 0; i < 10; i++) {
                needs.next(bar);
            }
        }
        Needs.Refill wash = needs.refill(Needs.WASH);
        Needs.Refill food = needs.refill(Needs.FOOD);
        Needs.Refill play = needs.refill(Needs.PLAY);

        assertThat(wash.fading()).isEqualTo(9);
        assertThat(wash.recolored()).containsExactly(9, 8);
        assertThat(food.fading()).isEqualTo(10);
        assertThat(food.recolored()).containsExactly(10, 9, 8);
        assertThat(play.fading()).isEqualTo(9);
        assertThat(play.recolored()).containsExactly(9, 8, 7);
        assertThat(wash.resumed() && food.resumed() && play.resumed()).isTrue();
    }

    @Test
    void aNearlyEmptyFoodOrPlayBarKeepsEmptyingAfterARefill() {
        Needs needs = new Needs();
        for (int i = 0; i < 19; i++) {
            needs.next(Needs.FOOD);
            needs.next(Needs.PLAY);
            needs.next(Needs.WASH);
        }
        assertThat(needs.level(Needs.FOOD)).isEqualTo(-1);

        Needs.Refill food = needs.refill(Needs.FOOD);
        Needs.Refill play = needs.refill(Needs.PLAY);
        Needs.Refill wash = needs.refill(Needs.WASH);

        // v1 stopped the regression of the food and play bars here (index out of the bar).
        assertThat(food.fading()).isEqualTo(1);
        assertThat(food.recolored()).containsExactly(1, 0);
        assertThat(food.resumed()).isTrue();
        assertThat(play.fading()).isZero();
        assertThat(play.recolored()).containsExactly(0);
        assertThat(play.resumed()).isTrue();
        assertThat(wash.recolored()).containsExactly(0);
        assertThat(wash.resumed()).isTrue();
        // The regression goes on down to zero, then the bar is empty.
        assertThat(needs.next(Needs.FOOD)).isZero();
        assertThat(needs.next(Needs.FOOD)).isEqualTo(-1);
        assertThat(needs.next(Needs.PLAY)).isEqualTo(-1);
    }

    @Test
    void aFoodBarWithTwoSegmentsLeftRecolorsOnlyExistingSegments() {
        Needs needs = new Needs();
        for (int i = 0; i < 17; i++) {
            needs.next(Needs.FOOD);
        }
        assertThat(needs.level(Needs.FOOD)).isEqualTo(1);

        Needs.Refill food = needs.refill(Needs.FOOD);

        assertThat(food.fading()).isEqualTo(3);
        assertThat(food.recolored()).containsExactly(3, 2, 1);
        assertThat(food.resumed()).isTrue();
    }

    @Test
    void aHundredDropsWashThePet() {
        Needs needs = new Needs();
        for (int i = 0; i < 99; i++) {
            assertThat(needs.drop()).isFalse();
        }
        assertThat(needs.drop()).isTrue();
        assertThat(needs.drop()).isFalse();
    }
}
