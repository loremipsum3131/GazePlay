package net.gazeplay.app;

import net.gazeplay.app.CalibrationCheck.Point;
import net.gazeplay.app.CalibrationCheck.Quality;
import net.gazeplay.app.CalibrationCheck.Result;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class CalibrationCheckTest {

    private static final long MS = 1_000_000L;
    private static final double WIDTH = 1000;
    private static final double HEIGHT = 800;
    private static final double DIAGONAL = Math.hypot(WIDTH, HEIGHT);
    private static final List<Point> TARGETS = CalibrationCheck.targets(WIDTH, HEIGHT, 50);

    private final CalibrationCheck check = new CalibrationCheck(TARGETS, DIAGONAL);
    private long now = 1_000 * MS;

    /** Samples every 10 ms at {@code position} for {@code millis}; the last result produced, if any. */
    private Optional<Result> look(Point position, long millis) {
        Optional<Result> last = Optional.empty();
        for (long t = 0; t < millis; t += 10) {
            Optional<Result> result = check.offer(position, now);
            if (result.isPresent()) {
                last = result;
            }
            now += 10 * MS;
        }
        return last;
    }

    private static Point plus(Point point, double dx, double dy) {
        return new Point(point.x() + dx, point.y() + dy);
    }

    @Test
    void nineTargetsAtTheCornersTheMiddlesOfTheEdgesAndTheCentre() {
        assertThat(TARGETS).containsExactly(
            new Point(50, 50), new Point(500, 50), new Point(950, 50),
            new Point(50, 400), new Point(500, 400), new Point(950, 400),
            new Point(50, 750), new Point(500, 750), new Point(950, 750));
    }

    @Test
    void qualityThresholdsInPercentOfTheDiagonal() {
        assertThat(Quality.of(0)).isEqualTo(Quality.GOOD);
        assertThat(Quality.of(CalibrationCheck.GOOD_PERCENT)).isEqualTo(Quality.GOOD);
        assertThat(Quality.of(3.01)).isEqualTo(Quality.FAIR);
        assertThat(Quality.of(CalibrationCheck.FAIR_PERCENT)).isEqualTo(Quality.FAIR);
        assertThat(Quality.of(6.01)).isEqualTo(Quality.POOR);
    }

    @Test
    void resultInPixelsAndPercent() {
        Result result = Result.of(new Point(0, 0), new Point(30, 40), 1000);
        assertThat(result.pixels()).isEqualTo(50);
        assertThat(result.percent()).isEqualTo(5);
        assertThat(result.quality()).isEqualTo(Quality.FAIR);
    }

    @Test
    void theCentreFirstThenClockwiseFromTheTopLeftCorner() {
        assertThat(check.active()).isEqualTo(4);
        List<Integer> seen = new java.util.ArrayList<>();
        while (!check.finished()) {
            seen.add(check.active());
            look(TARGETS.get(check.active()), 1400);
        }
        assertThat(seen).containsExactly(4, 0, 1, 2, 5, 8, 7, 6, 3);
        assertThat(check.active()).isEqualTo(-1);
        assertThat(check.results()).hasSize(9).allMatch(result -> result.pixels() == 0);
    }

    @Test
    void theMeanAfterTheSettlingTime() {
        Point centre = TARGETS.get(4);
        // The eye lands 30 px off, then rests 10 px right of the target: only the rest is measured.
        assertThat(look(plus(centre, 30, 0), 300)).isEmpty();
        Optional<Result> result = look(plus(centre, 10, 0), 1100);
        assertThat(result).isPresent();
        assertThat(result.get().measured().x()).isCloseTo(centre.x() + 10, within(1e-9));
        assertThat(result.get().pixels()).isCloseTo(10, within(1e-9));
        assertThat(result.get().percent()).isCloseTo(1000 / DIAGONAL, within(1e-9));
        assertThat(check.result(4)).isSameAs(result.get());
        assertThat(check.active()).isZero();
    }

    @Test
    void noResultBeforeTheEndOfTheFixation() {
        assertThat(look(TARGETS.get(4), 1290)).isEmpty();
        assertThat(check.result(4)).isNull();
        assertThat(look(TARGETS.get(4), 20)).isPresent();
    }

    @Test
    void aGazeNearerAnotherTargetIsNotMeasured() {
        // Still resting on the previous target: never measured for the next one.
        assertThat(look(TARGETS.get(0), 3000)).isEmpty();
        assertThat(check.active()).isEqualTo(4);
    }

    @Test
    void anOffsetTargetIsMeasuredWhileStillNearestTheActiveTarget() {
        Optional<Result> result = look(plus(TARGETS.get(4), -30, 40), 1400);
        assertThat(result).isPresent();
        assertThat(result.get().pixels()).isCloseTo(50, within(1e-9));
        assertThat(result.get().quality()).isEqualTo(Quality.FAIR);
    }

    @Test
    void aLostGazeStartsTheFixationAgain() {
        look(TARGETS.get(4), 1000);
        check.lost();
        assertThat(look(TARGETS.get(4), 1000)).isEmpty();
        assertThat(look(TARGETS.get(4), 400)).isPresent();
    }

    @Test
    void aMoveStartsTheFixationAgain() {
        look(TARGETS.get(4), 1000);
        double away = check.stabilityRadius() + 1;
        assertThat(look(plus(TARGETS.get(4), away, 0), 1000)).isEmpty();
        assertThat(look(plus(TARGETS.get(4), away, 0), 400)).isPresent();
    }

    @Test
    void stabilityRadiusFollowsTheDiagonalWithAMinimum() {
        assertThat(check.stabilityRadius()).isCloseTo(DIAGONAL * 0.04, within(1e-9));
        CalibrationCheck small = new CalibrationCheck(CalibrationCheck.targets(300, 200, 10), 360);
        assertThat(small.stabilityRadius()).isEqualTo(CalibrationCheck.MINIMUM_RADIUS);
    }

    @Test
    void restartForgetsTheResults() {
        look(TARGETS.get(4), 1400);
        check.restart();
        assertThat(check.results()).isEmpty();
        assertThat(check.active()).isEqualTo(4);
    }

    @Test
    void meanPercent() {
        assertThat(CalibrationCheck.meanPercent(List.of())).isEmpty();
        assertThat(CalibrationCheck.meanPercent(List.of(Result.of(new Point(0, 0), new Point(10, 0), 1000),
            Result.of(new Point(0, 0), new Point(30, 0), 1000)))).contains(2.0);
    }

    @Test
    void nineTargetsRequired() {
        assertThatThrownBy(() -> check.place(TARGETS.subList(0, 8), DIAGONAL))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
