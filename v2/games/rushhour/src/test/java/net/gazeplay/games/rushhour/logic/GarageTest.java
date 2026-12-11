package net.gazeplay.games.rushhour.logic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GarageTest {

    private static Garage garage(CarSpec... cars) {
        return new Garage(new Level(List.of(cars)));
    }

    @Test
    void aCarMovesOneCellAlongItsAxis() {
        Garage garage = garage(new CarSpec(0, 2, 2, 1, true), new CarSpec(3, 3, 1, 2, false));
        assertThat(garage.move(0, 1)).isEqualTo(new Garage.Move(true, false));
        assertThat(garage.column(0)).isEqualTo(1);
        assertThat(garage.row(0)).isEqualTo(2);
        assertThat(garage.move(1, -1).moved()).isTrue();
        assertThat(garage.column(1)).isEqualTo(3);
        assertThat(garage.row(1)).isEqualTo(2);
    }

    @Test
    void aMoveIntoAnotherCarIsUndone() {
        Garage garage = garage(new CarSpec(0, 2, 2, 1, true), new CarSpec(2, 1, 1, 3, false));
        assertThat(garage.move(0, 1)).isEqualTo(new Garage.Move(false, false));
        assertThat(garage.column(0)).isZero();

        // Cars side by side or corner to corner do not touch.
        Garage other = garage(new CarSpec(0, 2, 2, 1, true), new CarSpec(2, 3, 1, 2, false));
        assertThat(other.move(0, 1)).isEqualTo(new Garage.Move(true, false));
        assertThat(other.move(1, -1)).isEqualTo(new Garage.Move(false, false));
        assertThat(other.row(1)).isEqualTo(3);
        assertThat(other.move(0, -1).moved()).isTrue();
        assertThat(other.move(1, -1).moved()).isTrue();
        assertThat(other.row(1)).isEqualTo(2);
    }

    @Test
    void theWallStopsTheCarsOnEverySide() {
        Garage garage = garage(new CarSpec(0, 2, 2, 1, true), new CarSpec(0, 0, 1, 2, false),
            new CarSpec(4, 5, 2, 1, true), new CarSpec(5, 0, 1, 3, false), new CarSpec(2, 4, 1, 2, false));
        assertThat(garage.move(0, -1).moved()).isFalse();
        assertThat(garage.move(1, -1).moved()).isFalse();
        assertThat(garage.move(2, 1).moved()).isFalse();
        assertThat(garage.move(4, 1).moved()).isFalse();
        assertThat(garage.move(3, -1).moved()).isFalse();
        // The right wall, beside the door.
        Garage other = garage(new CarSpec(0, 2, 2, 1, true), new CarSpec(4, 0, 2, 1, true));
        assertThat(other.move(1, 1).moved()).isFalse();
        assertThat(other.column(1)).isEqualTo(4);
    }

    @Test
    void theTaxiLeavesThroughTheDoorAndWinsOnceOutOfTheGround() {
        Garage garage = garage(new CarSpec(4, 2, 2, 1, true));
        // Columns 5-6 and 6-7: in the door, still on the ground.
        assertThat(garage.move(0, 1)).isEqualTo(new Garage.Move(true, false));
        assertThat(garage.move(0, 1)).isEqualTo(new Garage.Move(true, false));
        assertThat(garage.taxiFreed()).isFalse();
        // Columns 7-8: beyond the wall.
        assertThat(garage.move(0, 1)).isEqualTo(new Garage.Move(true, true));
        assertThat(garage.taxiFreed()).isTrue();
        // It may go on, and come back through the door.
        assertThat(garage.move(0, 1)).isEqualTo(new Garage.Move(true, true));
        assertThat(garage.move(0, -1).moved()).isTrue();
        assertThat(garage.move(0, -1)).isEqualTo(new Garage.Move(true, false));
    }

    @Test
    void anyHorizontalCarOfTheDoorRowMayLeaveButOnlyTheTaxiWins() {
        Garage garage = garage(new CarSpec(0, 2, 2, 1, true), new CarSpec(3, 2, 3, 1, true));
        for (int i = 0; i < 6; i++) {
            assertThat(garage.move(1, 1)).isEqualTo(new Garage.Move(true, false));
        }
        assertThat(garage.column(1)).isEqualTo(9);
    }

    @Test
    void theWinIsCheckedOnTheAttemptedPositionBeforeTheCollisions() {
        // v1: the taxi listener ran before checkIntersections, which then undid the move.
        Garage garage = garage(new CarSpec(6, 2, 2, 1, true), new CarSpec(8, 2, 2, 1, true));
        assertThat(garage.move(0, 1)).isEqualTo(new Garage.Move(false, true));
        assertThat(garage.column(0)).isEqualTo(6);
        assertThat(garage.taxiFreed()).isFalse();
    }

    @Test
    void aCarPushesOneCellAtATime() {
        Garage garage = garage(new CarSpec(0, 2, 2, 1, true));
        assertThatThrownBy(() -> garage.move(0, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> garage.move(0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CarSpec(0, 0, 0, 1, true)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Level(List.of())).isInstanceOf(IllegalArgumentException.class);
    }
}
