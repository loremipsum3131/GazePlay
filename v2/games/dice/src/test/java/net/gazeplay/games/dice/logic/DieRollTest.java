package net.gazeplay.games.dice.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DieRollTest {

    /** Returns scripted values and records the bounds asked for. */
    private static final class ScriptedRandom implements RandomGenerator {
        private final int[] values;
        private final List<Integer> bounds = new ArrayList<>();
        private int next;

        ScriptedRandom(int... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int bound) {
            bounds.add(bound);
            return values[next++];
        }

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }
    }

    @Test
    void drawsFourNumbersInTheV1Order() {
        ScriptedRandom random = new ScriptedRandom(0, 100, 0, 200);

        DieRoll roll = DieRoll.roll(random);

        assertThat(random.bounds).containsExactly(1, 360, 1, 360);
        assertThat(roll.spinX()).isEqualTo(820);
        assertThat(roll.spinY()).isEqualTo(920);
        assertThat(roll.restX()).isEqualTo(810);
        assertThat(roll.restY()).isEqualTo(900);
        assertThat(roll.face()).isEqualTo(DieRoll.face(90, 180));
    }

    @ParameterizedTest
    @CsvSource({"720, 720", "764, 720", "765, 720", "766, 810", "809, 810", "1079, 1080", "810, 810"})
    void squaresUpToTheNearestQuarterTurnRoundingHalfWayDown(int angle, int expected) {
        assertThat(DieRoll.squareUp(angle)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "90, 0, 3", "90, 90, 3", "90, 180, 3", "90, 270, 3",
        "270, 0, 4", "270, 90, 4", "270, 180, 4", "270, 270, 4",
        "0, 0, 1", "180, 180, 1",
        "180, 0, 6", "0, 180, 6",
        "0, 270, 2", "180, 90, 2",
        "0, 90, 5", "180, 270, 5"})
    void facesFollowTheV1Table(int x, int y, int face) {
        assertThat(DieRoll.face(x, y)).isEqualTo(face);
    }

    @Test
    void rejectsAnAngleThatIsNotARestPosition() {
        assertThatThrownBy(() -> DieRoll.face(45, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DieRoll.face(0, 360)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void everyThrowSpinsTwoToThreeTurnsAndShowsAFace() {
        SplittableRandom random = new SplittableRandom(7);
        Set<Integer> faces = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            DieRoll roll = DieRoll.roll(random);
            assertThat(roll.spinX()).isBetween(720, 1079);
            assertThat(roll.spinY()).isBetween(720, 1079);
            assertThat(roll.restX() % 90).isZero();
            assertThat(roll.restY() % 90).isZero();
            assertThat(Math.abs(roll.restX() - roll.spinX())).isLessThanOrEqualTo(45);
            assertThat(Math.abs(roll.restY() - roll.spinY())).isLessThanOrEqualTo(45);
            assertThat(roll.face()).isEqualTo(DieRoll.face(roll.restX() % 360, roll.restY() % 360));
            faces.add(roll.face());
        }
        assertThat(faces).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 6);
    }

    @Test
    void theSameSeedGivesTheSameThrows() {
        SplittableRandom first = new SplittableRandom(42);
        SplittableRandom second = new SplittableRandom(42);
        for (int i = 0; i < 50; i++) {
            assertThat(DieRoll.roll(first)).isEqualTo(DieRoll.roll(second));
        }
    }
}
