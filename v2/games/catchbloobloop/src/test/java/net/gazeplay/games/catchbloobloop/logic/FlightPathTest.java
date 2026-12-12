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
        assertThat(path.at(0).x()).isCloseTo(from.x(), within(1e-6));
        assertThat(path.at(0).y()).isCloseTo(from.y(), within(1e-6));
        assertThat(path.at(1).x()).isCloseTo(to.x(), within(1e-6));
        assertThat(path.at(1).y()).isCloseTo(to.y(), within(1e-6));
        for (double t = 0; t <= 1; t += 0.005) {
            Spots.Spot at = path.at(t);
            assertThat(at.x()).isBetween(MARGIN - 1e-9, WIDTH - MARGIN + 1e-9);
            assertThat(at.y()).isBetween(MARGIN - 1e-9, HEIGHT - MARGIN + 1e-9);
        }
    }

    @Test
    void itZigzagsAcrossTheWholeScreenEvenForAShortHop() {
        FlightPath path = new FlightPath(new Spots.Spot(700, 600), new Spots.Spot(1000, 500), WIDTH, HEIGHT, MARGIN,
            true);
        double left = WIDTH;
        double right = 0;
        double top = HEIGHT;
        double bottom = 0;
        int turnsOfDirection = 0;
        double lastDx = 0;
        Spots.Spot last = path.at(0);
        for (double t = 0.01; t <= 1; t += 0.01) {
            Spots.Spot at = path.at(t);
            left = Math.min(left, at.x());
            right = Math.max(right, at.x());
            top = Math.min(top, at.y());
            bottom = Math.max(bottom, at.y());
            double dx = at.x() - last.x();
            if (dx * lastDx < 0) {
                turnsOfDirection++;
            }
            if (dx != 0) {
                lastDx = dx;
            }
            last = at;
        }
        assertThat(right - left).as("crosses the screen").isGreaterThan(0.75 * (WIDTH - 2 * MARGIN));
        assertThat(bottom - top).isGreaterThan(0.6 * (HEIGHT - 2 * MARGIN));
        assertThat(turnsOfDirection).as("a zigzag").isGreaterThanOrEqualTo(2);
    }

    @Test
    void constantSpeedAlongTheCurve() {
        FlightPath path = new FlightPath(new Spots.Spot(300, 500), new Spots.Spot(1500, 600), WIDTH, HEIGHT, MARGIN,
            false);
        List<Double> steps = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            double arc = 0;
            for (int k = 1; k <= 20; k++) {
                arc += path.at((i - 1 + k / 20.0) / 100).distanceTo(path.at((i - 1 + (k - 1) / 20.0) / 100));
            }
            steps.add(arc);
        }
        double mean = steps.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        assertThat(steps).allSatisfy(step -> assertThat(step).isCloseTo(mean, within(mean * 0.35)));
    }

    @Test
    void heLeansStronglyIntoTheFlightAndTakesOffAndLandsUpright() {
        FlightPath path = new FlightPath(new Spots.Spot(300, 540), new Spots.Spot(1600, 540), WIDTH, HEIGHT, MARGIN,
            true);
        assertThat(path.tilt(0)).isZero();
        assertThat(path.tilt(1)).isCloseTo(0, within(1e-9));
        double strongest = 0;
        for (double t = 0; t <= 1; t += 0.01) {
            assertThat(Math.abs(path.tilt(t))).isLessThanOrEqualTo(FlightPath.MAX_TILT + 1e-9);
            strongest = Math.max(strongest, Math.abs(path.tilt(t)));
        }
        assertThat(strongest).isGreaterThan(25);
        assertThat(FlightPath.MAX_TILT).isEqualTo(35);
    }

    @Test
    void theTurnsAreWhereHeIsSquashed() {
        FlightPath path = new FlightPath(new Spots.Spot(300, 540), new Spots.Spot(1600, 540), WIDTH, HEIGHT, MARGIN,
            true);
        double max = 0;
        double min = 1;
        for (double t = 0.02; t <= 0.98; t += 0.01) {
            double turn = path.turn(t);
            assertThat(turn).isBetween(0.0, 1.0);
            max = Math.max(max, turn);
            min = Math.min(min, turn);
        }
        assertThat(max).isGreaterThan(0.8);
        assertThat(min).isLessThan(0.3);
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
