package net.gazeplay.games.catchbloobloop.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

class SpotsTest {

    private static final double WIDTH = 1920;
    private static final double HEIGHT = 1080;

    @ParameterizedTest
    @ValueSource(doubles = {80, 150, 240})
    void everyPlaceIsInsideTheAreaAndFarFromThePreviousOne(double extent) {
        SplittableRandom random = new SplittableRandom(7);
        Spots.Spot previous = Spots.next(random, WIDTH, HEIGHT, extent, null);
        for (int i = 0; i < 2000; i++) {
            Spots.Spot next = Spots.next(random, WIDTH, HEIGHT, extent, previous);
            assertThat(next.x()).isBetween(extent, WIDTH - extent);
            assertThat(next.y()).isBetween(extent, HEIGHT - extent);
            assertThat(next.distanceTo(previous)).isGreaterThanOrEqualTo(Spots.minDistance(WIDTH, HEIGHT));
            previous = next;
        }
    }

    /**
     * The large BlooBloop on a 1920 x 1080 screen (box 605 px, extent 370 px): a third of the diagonal is not always
     * possible, but the point he was caught at is always outside his new box.
     */
    @Test
    void aLargeBlooBloopNeverReappearsOverThePlaceHeWasCaughtAt() {
        double extent = 370;
        double halfBox = 605 / 2.0;
        SplittableRandom random = new SplittableRandom(13);
        Spots.Spot previous = Spots.next(random, WIDTH, HEIGHT, extent, null);
        for (int i = 0; i < 2000; i++) {
            Spots.Spot next = Spots.next(random, WIDTH, HEIGHT, extent, previous);
            assertThat(next.x()).isBetween(extent, WIDTH - extent);
            assertThat(next.y()).isBetween(extent, HEIGHT - extent);
            assertThat(Math.max(Math.abs(next.x() - previous.x()), Math.abs(next.y() - previous.y())))
                .isGreaterThan(halfBox);
            previous = next;
        }
    }

    @Test
    void theWantedDistanceIsAThirdOfTheDiagonal() {
        assertThat(Spots.minDistance(300, 400)).isEqualTo(500.0 / 3);
    }

    @Test
    void withoutEnoughRoomTheFarthestCornerOfTheAllowedRectangleIsChosen() {
        // A huge BlooBloop: centres only within 400..800 x 400..600, all closer than a third of the diagonal (520).
        SplittableRandom random = new SplittableRandom(3);
        Spots.Spot previous = new Spots.Spot(500, 450);
        Spots.Spot next = Spots.next(random, 1200, 1000, 400, previous);
        assertThat(next).isEqualTo(new Spots.Spot(800, 600));
    }

    @Test
    void anAreaSmallerThanTheBoxGivesItsMiddle() {
        Spots.Spot spot = Spots.next(new SplittableRandom(1), 300, 200, 400, null);
        assertThat(spot).isEqualTo(new Spots.Spot(150, 100));
    }

    @Test
    void theFirstPlaceIsAnywhereInTheArea() {
        SplittableRandom random = new SplittableRandom(11);
        double minX = WIDTH;
        double maxX = 0;
        for (int i = 0; i < 500; i++) {
            Spots.Spot spot = Spots.next(random, WIDTH, HEIGHT, 100, null);
            minX = Math.min(minX, spot.x());
            maxX = Math.max(maxX, spot.x());
        }
        assertThat(minX).isLessThan(300);
        assertThat(maxX).isGreaterThan(WIDTH - 300);
    }
}
