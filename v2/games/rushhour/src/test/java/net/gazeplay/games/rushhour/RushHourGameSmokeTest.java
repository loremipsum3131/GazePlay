package net.gazeplay.games.rushhour;

import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.rushhour.logic.CarSpec;
import net.gazeplay.games.rushhour.logic.Garage;
import net.gazeplay.games.rushhour.logic.Level;
import net.gazeplay.games.rushhour.logic.Levels;
import net.gazeplay.games.rushhour.logic.Solver;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/** Plays each level with a simulated gaze (select a car, push it), then checks that nothing leaks. */
@Tag("fx")
class RushHourGameSmokeTest {

    /** Fixation of 300 ms, without start delay (v1 {@code Car}: a timeline of the fixation length). */
    private static final Settings FAST = new Settings(Duration.ofMillis(300), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration SELECT = Duration.ofMillis(550);
    /** The harness window is 1280 x 800: cells of 100 px, the ground at x = 240. */
    private static final int CELL = 100;

    private static Predicate<Node> car(int index) {
        return node -> node instanceof Rectangle && node.getStyleClass().contains(RushHourBoard.CAR_STYLE_CLASS)
            && Integer.valueOf(index).equals(node.getUserData());
    }

    @ParameterizedTest
    @EnumSource(RushHourVariant.class)
    void eachLevelShowsItsCarsAndACarSelectedByTheGazeIsPushedOneCell(RushHourVariant variant) {
        Level level = Levels.level(variant.number());
        try (GameHarness harness = GameHarness.launch(RushHourGame.class, variant, FAST)) {
            assertThat(carCount(harness)).isEqualTo(level.cars().size());
            for (int car = 0; car < level.cars().size(); car++) {
                CarSpec spec = level.cars().get(car);
                assertThat(bounds(harness, car)).containsExactly(CELL + spec.x() * CELL, CELL + spec.y() * CELL,
                    spec.width() * CELL, spec.height() * CELL);
                assertThat(opacity(harness, car)).isEqualTo(CarView.IDLE_OPACITY);
            }

            int[] push = firstLegalPush(level);
            push(harness, push[0], push[1]);
            CarSpec spec = level.cars().get(push[0]);
            int column = spec.x() + (spec.horizontal() ? push[1] : 0);
            int row = spec.y() + (spec.horizontal() ? 0 : push[1]);
            assertThat(bounds(harness, push[0])[0]).isEqualTo(CELL + column * CELL);
            assertThat(bounds(harness, push[0])[1]).isEqualTo(CELL + row * CELL);
            // Leaving it by a side (the gaze going away) released it.
            assertThat(opacity(harness, push[0])).isEqualTo(CarView.IDLE_OPACITY);
        }
    }

    @Test
    void theGaugeFillsOverTheCarAndAShortGlanceSelectsNothing() {
        try (GameHarness harness = GameHarness.launch(RushHourGame.class, RushHourVariant.LEVEL_1, FAST)) {
            harness.lookAway();
            // Car 2 (vertical, column 0, rows 3-5): the gauge is centred on it and filling.
            harness.fixate(car(2), Duration.ofMillis(100));
            double[] gauge = gauge(harness);
            assertThat(gauge[0]).isEqualTo(1);
            assertThat(gauge[1]).isGreaterThan(0).isLessThan(1);
            assertThat(gauge[2]).isEqualTo(CELL + 0.5 * CELL);
            assertThat(gauge[3]).isEqualTo(CELL + 4.5 * CELL);
            harness.lookAway();
            assertThat(gauge(harness)[0]).isZero();
            assertThat(gauge(harness)[1]).isZero();
            assertThat(opacity(harness, 2)).isEqualTo(CarView.IDLE_OPACITY);

            // Long enough: selected, opaque, the full gauge stays shown while the gaze is on the car.
            harness.fixate(car(2), SELECT);
            assertThat(opacity(harness, 2)).isEqualTo(1);
            assertThat(gauge(harness)[0]).isEqualTo(1);
            assertThat(gauge(harness)[1]).isEqualTo(1);
            harness.lookAway();
            assertThat(opacity(harness, 2)).isEqualTo(CarView.IDLE_OPACITY);
        }
    }

    @Test
    void aSelectedCarFollowsTheGazeAlongItsAxisAndStopsAtAnObstacle() {
        try (GameHarness harness = GameHarness.launch(RushHourGame.class, RushHourVariant.LEVEL_1, FAST)) {
            harness.lookAway();
            // Car 4 (vertical, column 3, rows 1-3): up once, then up again into the wall.
            harness.fixate(car(4), SELECT);
            assertThat(opacity(harness, 4)).isEqualTo(1);
            harness.fixatePoint(car(4), CELL + 3.5 * CELL, CELL + 0.75 * CELL, Duration.ofMillis(150));
            assertThat(bounds(harness, 4)[1]).isEqualTo(CELL);
            // It moved under the gaze: still selected, the gauge hidden.
            assertThat(opacity(harness, 4)).isEqualTo(1);
            assertThat(gauge(harness)[0]).isZero();

            harness.fixatePoint(car(4), CELL + 3.5 * CELL, 0.5 * CELL, Duration.ofMillis(150));
            assertThat(bounds(harness, 4)[1]).isEqualTo(CELL);
            assertThat(opacity(harness, 4)).isEqualTo(CarView.IDLE_OPACITY);

            // A selected car left by a side is released without moving.
            harness.lookAway();
            harness.fixate(car(4), SELECT);
            harness.fixatePoint(car(4), CELL + 4.5 * CELL, CELL + 1.5 * CELL, Duration.ofMillis(150));
            assertThat(bounds(harness, 4)[1]).isEqualTo(CELL);
            assertThat(opacity(harness, 4)).isEqualTo(CarView.IDLE_OPACITY);

            // A car that is not selected does not move.
            harness.lookAway();
            harness.fixate(car(4), Duration.ofMillis(100));
            harness.fixatePoint(car(4), CELL + 3.5 * CELL, CELL + 3.5 * CELL + CELL, Duration.ofMillis(150));
            assertThat(bounds(harness, 4)[1]).isEqualTo(CELL);
        }
    }

    @Test
    void freeingTheTaxiWinsAndTheNextLevelFollows() {
        Level level = Levels.level(1);
        List<Solver.Push> solution = Solver.solve(level).orElseThrow();
        try (GameHarness harness = GameHarness.launch(RushHourGame.class, RushHourVariant.LEVEL_1, FAST)) {
            for (Solver.Push push : solution) {
                assertThat(harness.goalsReached()).isZero();
                push(harness, push.car(), push.way());
            }
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(bounds(harness, Level.TAXI)[0]).isEqualTo(CELL + (Garage.WIDTH + 1) * CELL);

            // After the win transition (about 7 s), level 2.
            harness.lookAway();
            CarSpec taxi = Levels.level(2).cars().get(Level.TAXI);
            harness.waitUntil(() -> carCount(harness) == Levels.level(2).cars().size()
                    && bounds(harness, Level.TAXI)[0] == CELL + taxi.x() * CELL,
                Duration.ofSeconds(15), "level 2");
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    /** Selects {@code car} by a fixation, then looks just beyond its end on the {@code way} side. */
    private static void push(GameHarness harness, int car, int way) {
        harness.lookAway();
        harness.fixate(car(car), SELECT);
        assertThat(opacity(harness, car)).as("car %d selected", car).isEqualTo(1);
        double[] bounds = bounds(harness, car);
        boolean horizontal = bounds[2] > bounds[3];
        double x = horizontal ? (way > 0 ? bounds[0] + bounds[2] + CELL / 4.0 : bounds[0] - CELL / 4.0)
            : bounds[0] + bounds[2] / 2;
        double y = horizontal ? bounds[1] + bounds[3] / 2
            : (way > 0 ? bounds[1] + bounds[3] + CELL / 4.0 : bounds[1] - CELL / 4.0);
        double before = horizontal ? bounds[0] : bounds[1];
        harness.fixatePoint(car(car), x, y, Duration.ofMillis(150));
        double[] after = bounds(harness, car);
        assertThat(horizontal ? after[0] : after[1]).as("car %d pushed", car).isEqualTo(before + way * CELL);
        harness.lookAway();
    }

    private static int[] firstLegalPush(Level level) {
        Garage garage = new Garage(level);
        for (int car = 0; car < garage.carCount(); car++) {
            CarSpec spec = level.cars().get(car);
            for (int way : new int[] {-1, 1}) {
                int column = spec.x() + (spec.horizontal() ? way : 0);
                int row = spec.y() + (spec.horizontal() ? 0 : way);
                if (!garage.blocked(car, column, row)) {
                    return new int[] {car, way};
                }
            }
        }
        throw new AssertionError("No car can move");
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static double[] bounds(GameHarness harness, int car) {
        Node node = harness.find(car(car));
        return FxToolkit.call(() -> {
            Rectangle rectangle = (Rectangle) node;
            return new double[] {rectangle.getX(), rectangle.getY(), rectangle.getWidth(), rectangle.getHeight()};
        });
    }

    private static double opacity(GameHarness harness, int car) {
        Node node = harness.find(car(car));
        return FxToolkit.call(node::getOpacity);
    }

    private static int carCount(GameHarness harness) {
        Node garage = harness.find(node -> node.getStyleClass().contains(RushHourBoard.GARAGE_STYLE_CLASS));
        return FxToolkit.call(() -> (int) ((javafx.scene.Parent) garage).getChildrenUnmodifiable().stream()
            .filter(node -> node.getStyleClass().contains(RushHourBoard.CAR_STYLE_CLASS)).count());
    }

    /** Opacity, progress, centre x and centre y of the gauge, in the garage's coordinates. */
    private static double[] gauge(GameHarness harness) {
        Node node = harness.find(n -> n instanceof ProgressIndicator
            && n.getStyleClass().contains(RushHourBoard.GAUGE_STYLE_CLASS));
        return FxToolkit.call(() -> new double[] {node.getOpacity(), ((ProgressIndicator) node).getProgress(),
            node.getLayoutX() + ((ProgressIndicator) node).getWidth() / 2,
            node.getLayoutY() + ((ProgressIndicator) node).getHeight() / 2});
    }
}
