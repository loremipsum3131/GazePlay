package net.gazeplay.games.catchbloobloop.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FlightPathTest {

    private static final double WIDTH = 1920;
    private static final double HEIGHT = 1080;
    private static final double MARGIN = 150;

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void startsWhereHeWasCaughtEndsAtHisNewPlaceAndStaysInside(boolean upFirst) {
        Spots.Spot from = new Spots.Spot(300, 800);
        Spots.Spot to = new Spots.Spot(1600, 300);
        FlightPath path = new FlightPath(from, to, WIDTH, HEIGHT, MARGIN, upFirst);
        assertThat(path.at(0)).isEqualTo(from);
        assertThat(path.at(1).x()).isCloseTo(to.x(), within(1e-9));
        assertThat(path.at(1).y()).isCloseTo(to.y(), within(1e-9));
        for (double t = 0; t <= 1; t += 0.01) {
            Spots.Spot at = path.at(t);
            assertThat(at.x()).isBetween(MARGIN - 1e-9, WIDTH - MARGIN + 1e-9);
            assertThat(at.y()).isBetween(MARGIN - 1e-9, HEIGHT - MARGIN + 1e-9);
        }
    }

    @Test
    void itIsACurveNotAStraightLine() {
        Spots.Spot from = new Spots.Spot(400, 540);
        Spots.Spot to = new Spots.Spot(1500, 540);
        FlightPath path = new FlightPath(from, to, WIDTH, HEIGHT, MARGIN, true);
        double highest = HEIGHT;
        double lowest = 0;
        for (double t = 0; t <= 1; t += 0.01) {
            highest = Math.min(highest, path.at(t).y());
            lowest = Math.max(lowest, path.at(t).y());
        }
        assertThat(highest).as("rises first").isLessThan(540 - 100);
        assertThat(lowest).as("then dips: a wave").isGreaterThan(540 + 50);
    }

    @Test
    void heLeansTowardsTheFlightAndTakesOffAndLandsUpright() {
        FlightPath right = new FlightPath(new Spots.Spot(300, 540), new Spots.Spot(1600, 540), WIDTH, HEIGHT, MARGIN,
            true);
        FlightPath left = new FlightPath(new Spots.Spot(1600, 540), new Spots.Spot(300, 540), WIDTH, HEIGHT, MARGIN,
            true);
        assertThat(right.tilt(0)).isZero();
        assertThat(right.tilt(1)).isCloseTo(0, within(1e-9));
        assertThat(right.tilt(0.5)).isPositive().isLessThanOrEqualTo(FlightPath.MAX_TILT);
        assertThat(left.tilt(0.5)).isNegative().isGreaterThanOrEqualTo(-FlightPath.MAX_TILT);
    }

    @Test
    void theGlideRisesThenFallsOneNoteAtATime() {
        List<Integer> steps = new ArrayList<>();
        for (double t = 0; t < 1; t += 0.005) {
            int step = FlightPath.glideStep(t);
            if (steps.isEmpty() || steps.getLast() != step) {
                steps.add(step);
            }
        }
        assertThat(steps).containsExactly(0, 1, 2, 3, 4, 5, 6, 7);
        assertThat(FlightPath.glideStep(1)).isEqualTo(FlightPath.GLIDE_KEYS.size() - 1);
        List<Integer> keys = FlightPath.GLIDE_KEYS;
        int top = keys.indexOf(keys.stream().max(Integer::compare).orElseThrow());
        assertThat(keys.subList(0, top + 1)).isSorted();
        assertThat(keys.subList(top, keys.size()).reversed()).isSorted();
    }
}
