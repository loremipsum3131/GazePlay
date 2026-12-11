package net.gazeplay.games.rushhour.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LevelsTest {

    static IntStream numbers() {
        return IntStream.rangeClosed(1, Levels.COUNT);
    }

    @ParameterizedTest
    @MethodSource("numbers")
    void theTaxiIsAHorizontalCarOfTwoCellsOnTheRowOfTheDoor(int number) {
        CarSpec taxi = Levels.level(number).cars().get(Level.TAXI);
        assertThat(taxi.horizontal()).isTrue();
        assertThat(taxi.width()).isEqualTo(2);
        assertThat(taxi.height()).isEqualTo(1);
        assertThat(taxi.y()).isEqualTo(Garage.DOOR_ROW);
    }

    @ParameterizedTest
    @MethodSource("numbers")
    void everyCarStartsInsideTheGarageAndOverlapsNoOtherCar(int number) {
        Level level = Levels.level(number);
        Garage garage = new Garage(level);
        for (int car = 0; car < garage.carCount(); car++) {
            CarSpec spec = level.cars().get(car);
            assertThat(spec.x()).as("level %d car %d", number, car).isBetween(0, Garage.WIDTH - spec.width());
            assertThat(spec.y()).as("level %d car %d", number, car).isBetween(0, Garage.HEIGHT - spec.height());
            assertThat(garage.blocked(car, spec.x(), spec.y())).as("level %d car %d overlaps", number, car).isFalse();
        }
        assertThat(garage.taxiFreed()).isFalse();
    }

    @ParameterizedTest
    @MethodSource("numbers")
    void everyCarIsOneCellWideAcrossItsAxis(int number) {
        for (CarSpec car : Levels.level(number).cars()) {
            assertThat(car.horizontal() ? car.height() : car.width()).as("%s", car).isEqualTo(1);
            assertThat(car.horizontal() ? car.width() : car.height()).as("%s", car).isBetween(2, 3);
        }
    }

    @ParameterizedTest
    @MethodSource("numbers")
    void everyLevelCanBeWon(int number) {
        Level level = Levels.level(number);
        List<Solver.Push> solution = Solver.solve(level).orElseThrow(() -> new AssertionError("No solution"));

        // Replaying the solution frees the taxi with its last push, and not before.
        Garage garage = new Garage(level);
        for (int i = 0; i < solution.size(); i++) {
            Solver.Push push = solution.get(i);
            Garage.Move move = garage.move(push.car(), push.way());
            assertThat(move.moved()).isTrue();
            assertThat(move.taxiFreed()).isEqualTo(i == solution.size() - 1);
        }
        assertThat(garage.taxiFreed()).isTrue();
    }

    @Test
    void theLevelsAreThoseOfV1() {
        // 346 cars in the 33 v1 setLevel methods.
        assertThat(numbers().map(n -> Levels.level(n).cars().size()).sum()).isEqualTo(346);
        // v1 setLevel0 and setLevel32, car by car.
        assertThat(Levels.level(1).cars()).containsExactly(
            new CarSpec(0, 2, 2, 1, true), new CarSpec(0, 1, 2, 1, true), new CarSpec(0, 3, 1, 3, false),
            new CarSpec(1, 5, 3, 1, true), new CarSpec(3, 1, 1, 3, false));
        assertThat(Levels.level(33).cars()).containsExactly(
            new CarSpec(3, 2, 2, 1, true), new CarSpec(0, 0, 1, 2, false), new CarSpec(1, 0, 2, 1, true),
            new CarSpec(1, 1, 1, 2, false), new CarSpec(2, 1, 1, 2, false), new CarSpec(3, 0, 1, 2, false),
            new CarSpec(4, 1, 2, 1, true), new CarSpec(5, 2, 1, 2, false), new CarSpec(5, 4, 1, 2, false),
            new CarSpec(0, 3, 3, 1, true), new CarSpec(0, 4, 2, 1, true));
    }

    @Test
    void levelsAreNumberedFromOneToThirtyThree() {
        assertThatThrownBy(() -> Levels.level(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Levels.level(34)).isInstanceOf(IllegalArgumentException.class);
    }
}
