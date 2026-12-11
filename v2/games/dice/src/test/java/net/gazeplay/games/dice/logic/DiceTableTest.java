package net.gazeplay.games.dice.logic;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiceTableTest {

    @Test
    void everyDieShowsOneBeforeTheFirstThrow() {
        DiceTable table = new DiceTable(4);

        assertThat(table.count()).isEqualTo(4);
        assertThat(table.rolling()).isFalse();
        assertThat(table.total()).isEqualTo(4);
        for (int i = 0; i < 4; i++) {
            assertThat(table.face(i)).isEqualTo(1);
        }
    }

    @Test
    void throwsEveryDieInOrderAndAddsThemUpAtRest() {
        DiceTable table = new DiceTable(3);
        SplittableRandom expected = new SplittableRandom(5);

        DieRoll[] rolls = table.roll(new SplittableRandom(5));

        assertThat(rolls).hasSize(3);
        int sum = 0;
        for (int i = 0; i < 3; i++) {
            assertThat(rolls[i]).isEqualTo(DieRoll.roll(expected));
            assertThat(table.face(i)).isEqualTo(rolls[i].face());
            sum += rolls[i].face();
        }
        assertThat(table.rolling()).isTrue();
        assertThat(table.settle()).isEqualTo(sum);
        assertThat(table.rolling()).isFalse();
        assertThat(table.total()).isEqualTo(sum);
    }

    @Test
    void refusesAThrowWhileTheDiceRoll() {
        DiceTable table = new DiceTable(2);
        SplittableRandom random = new SplittableRandom(9);
        table.roll(random);
        int total = table.total();

        assertThat(table.roll(random)).isEmpty();
        assertThat(table.total()).isEqualTo(total);

        table.settle();
        assertThat(table.roll(random)).hasSize(2);
    }

    @Test
    void needsAtLeastOneDie() {
        assertThatThrownBy(() -> new DiceTable(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
