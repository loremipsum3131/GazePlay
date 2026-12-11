package net.gazeplay.games.flowerofnumbers.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FlowerTest {

    private static Flower flower(int pistil) {
        Flower flower = new Flower();
        flower.init();
        flower.setPistil(pistil);
        return flower;
    }

    @Test
    void anObjectGoesToTheFirstEmptyCellOfItsPetal() {
        Flower flower = flower(7);

        assertThat(flower.add(Petal.DIGITS, 3)).isZero();
        assertThat(flower.add(Petal.DIGITS, 2)).isEqualTo(1);
        assertThat(flower.add(Petal.DIGITS, 5)).isEqualTo(2);
        flower.remove(Petal.DIGITS, 1);

        // v1 getIndexFirstEmptyCell: the freed cell is used again before the last one.
        assertThat(flower.firstEmptyCell(Petal.DIGITS)).isEqualTo(1);
        assertThat(flower.add(Petal.DIGITS, 4)).isEqualTo(1);
        assertThat(flower.get(Petal.DIGITS, 1)).isEqualTo(4);
        assertThat(flower.get(Petal.DIGITS, 3)).isZero();
    }

    @Test
    void aPetalIsFullAtItsCapacity() {
        Flower flower = flower(7);
        for (int i = 0; i < Petal.FINGERS.capacity(); i++) {
            assertThat(flower.petalIsFull(Petal.FINGERS)).isFalse();
            flower.add(Petal.FINGERS, 1);
        }

        assertThat(flower.petalIsFull(Petal.FINGERS)).isTrue();
        assertThat(flower.firstEmptyCell(Petal.FINGERS)).isEqualTo(-1);
        assertThatThrownBy(() -> flower.add(Petal.FINGERS, 1)).isInstanceOf(IllegalStateException.class);

        flower.remove(Petal.FINGERS, 2);
        assertThat(flower.petalIsFull(Petal.FINGERS)).isFalse();
    }

    @Test
    void theWordsPetalHoldsASingleWord() {
        Flower flower = flower(12);
        flower.add(Petal.WORDS, 5);

        assertThat(flower.petalIsFull(Petal.WORDS)).isTrue();
    }

    @Test
    void aPetalIsCompleteWhenItsValuesAddUpToThePistil() {
        Flower flower = flower(7);
        flower.add(Petal.MONEY, 5);
        assertThat(flower.petalIsComplete(Petal.MONEY)).isFalse();

        flower.add(Petal.MONEY, 2);
        assertThat(flower.petalIsComplete(Petal.MONEY)).isTrue();

        // Too much is not complete; taking an object back can make it complete again.
        flower.add(Petal.MONEY, 1);
        assertThat(flower.petalIsComplete(Petal.MONEY)).isFalse();
        flower.remove(Petal.MONEY, 2);
        assertThat(flower.petalIsComplete(Petal.MONEY)).isTrue();
    }

    @Test
    void theFlowerIsCompleteWhenEveryPetalIs() {
        Flower flower = flower(9);
        flower.add(Petal.DIGITS, 9);
        flower.add(Petal.WORDS, 9);
        flower.add(Petal.FINGERS, 5);
        flower.add(Petal.FINGERS, 4);
        flower.add(Petal.DICE, 6);
        flower.add(Petal.DICE, 3);
        flower.add(Petal.MONEY, 5);
        flower.add(Petal.MONEY, 2);
        assertThat(flower.isComplete()).isFalse();

        flower.add(Petal.MONEY, 2);
        assertThat(flower.isComplete()).isTrue();
    }

    @Test
    void anEmptyFlowerWithAnEmptyPistilIsComplete() {
        // v1: an initialised flower (pistil 0) is complete; the game always draws a pistil from 1 first.
        assertThat(flower(0).isComplete()).isTrue();
    }

    @Test
    void aWinIsCountedOncePerRound() {
        Flower flower = flower(1);
        assertThat(flower.claimWin()).isFalse();
        for (Petal petal : Petal.values()) {
            flower.add(petal, 1);
        }

        assertThat(flower.claimWin()).isTrue();
        assertThat(flower.claimWin()).isFalse();

        flower.init();
        flower.setPistil(1);
        for (Petal petal : Petal.values()) {
            flower.add(petal, 1);
        }
        assertThat(flower.claimWin()).isTrue();
    }

    @Test
    void initEmptiesEveryPetal() {
        Flower flower = flower(3);
        flower.add(Petal.DICE, 3);
        flower.init();

        assertThat(flower.pistil()).isZero();
        assertThat(flower.get(Petal.DICE, 0)).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void onlyPositiveValuesArePlaced(int value) {
        Flower flower = flower(3);

        assertThatThrownBy(() -> flower.add(Petal.DIGITS, value)).isInstanceOf(IllegalArgumentException.class);
    }
}
