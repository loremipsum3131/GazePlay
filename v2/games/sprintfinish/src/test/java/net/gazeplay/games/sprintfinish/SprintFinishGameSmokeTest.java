package net.gazeplay.games.sprintfinish;

import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.sprintfinish.logic.Courses;
import net.gazeplay.games.sprintfinish.logic.Direction;
import net.gazeplay.games.sprintfinish.logic.KeyLatch;
import net.gazeplay.games.sprintfinish.logic.Race;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays both games for real with a simulated gaze and keyboard, for every level, then checks that nothing leaks
 * (the keyboard filters on the scene included). The display's pointer (a gaze channel, as in v1) is parked
 * outside the window.
 */
@Tag("fx")
class SprintFinishGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    /** A fixation long enough to look at a gauge before it is full, even under load. */
    private static final Settings SLOW = new Settings(Duration.ofMillis(1500), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    /** The v1 countdown lasts 186 frames (about 3.1 s); generous under load. */
    private static final Duration START = Duration.ofSeconds(15);

    @ParameterizedTest
    @EnumSource(SprintFinishVariant.class)
    void aDogStopsWhileLookedAt(SprintFinishVariant variant) {
        try (GameHarness harness = GameHarness.launch(SprintFinishGame.class, variant, FAST)) {
            assertCourse(harness, variant);
            // In this 1280 x 800 window, some v1 dogs start inside a wall or a door and never move: hold one that
            // runs, found by playing the same level without gaze.
            String dog = SprintFinishBoard.DOG_STYLE + "-" + runningDog(harness, variant);
            double start = xOf(harness, dog);
            double cat = x(harness, SprintFinishBoard.CAT_STYLE);
            key(harness, KeyEvent.KEY_PRESSED, KeyCode.LEFT);
            // Dogs are held even during the countdown (v1). Without new samples, the gaze stays on the dog.
            harness.fixate(node -> dog.equals(node.getId()), Duration.ofMillis(300));
            harness.waitUntil(() -> x(harness, SprintFinishBoard.CAT_STYLE) != cat, START, "the race to start");
            harness.waitFor(Duration.ofMillis(300));
            assertThat(xOf(harness, dog)).isEqualTo(start);
            key(harness, KeyEvent.KEY_RELEASED, KeyCode.LEFT);

            harness.lookAway();
            harness.waitUntil(() -> xOf(harness, dog) != start, START, "the dog to run");
        }
    }

    @ParameterizedTest
    @EnumSource(SprintFinishVariant.class)
    void theCatRunsToTheGaze(SprintFinishVariant variant) {
        try (GameHarness harness = GameHarness.launch(SprintFinishMouseGame.class, variant, FAST)) {
            assertCourse(harness, variant);
            // Until the pointer moves, the cat runs to the top-left corner (v1).
            double start = x(harness, SprintFinishBoard.CAT_STYLE);
            harness.waitUntil(() -> x(harness, SprintFinishBoard.CAT_STYLE) < start, START, "the cat to run");

            // Then it turns to the point looked at, on its right (it was going left). Checked as soon as it moves:
            // later, a dog may catch it and the level restarts.
            double before = x(harness, SprintFinishBoard.CAT_STYLE);
            double[] cat = centre(harness, SprintFinishBoard.CAT_STYLE);
            harness.fixatePoint(node -> node.getStyleClass().contains(SprintFinishBoard.BACKGROUND_STYLE), cat[0] + 300,
                cat[1], Duration.ofMillis(150));
            harness.waitUntil(() -> x(harness, SprintFinishBoard.CAT_STYLE) > before + 20, START,
                "the cat to run to the gaze");
            harness.lookAway();
        }
    }

    @Test
    void theCatDrivenWithTheArrowKeysReachesItsBowlWhileTheDogIsLookedAt() {
        try (GameHarness harness = GameHarness.launch(SprintFinishGame.class, SprintFinishVariant.LEVEL_1, FAST)) {
            key(harness, KeyEvent.KEY_PRESSED, KeyCode.RIGHT);
            key(harness, KeyEvent.KEY_PRESSED, KeyCode.DOWN);
            // Held by the gaze during the countdown and the run (dogs are not held by the countdown).
            harness.fixate(node -> node.getStyleClass().contains(SprintFinishBoard.DOG_STYLE), Duration.ofMillis(300));
            harness.waitUntil(() -> harness.goalsReached() == 1, START, "the cat to reach its bowl");
            key(harness, KeyEvent.KEY_RELEASED, KeyCode.RIGHT);
            key(harness, KeyEvent.KEY_RELEASED, KeyCode.DOWN);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(harness.ended()).isFalse();
        }
    }

    @Test
    void lookingAtASwitchOpensItsDoors() {
        try (GameHarness harness = GameHarness.launch(SprintFinishGame.class, SprintFinishVariant.LEVEL_4, SLOW)) {
            double width = FxToolkit.call(() -> harness.context().widthProperty().get());
            double door = x(harness, SprintFinishBoard.DOOR_STYLE);
            double dog = x(harness, SprintFinishBoard.DOG_STYLE);
            harness.waitUntil(() -> x(harness, SprintFinishBoard.DOG_STYLE) != dog, START, "the dogs to run");

            harness.fixate(node -> node.getStyleClass().contains(SprintFinishBoard.GAUGE_STYLE), Duration.ofMillis(300));
            assertThat(opacity(harness, SprintFinishBoard.GAUGE_STYLE)).isEqualTo(1);
            assertThat(x(harness, SprintFinishBoard.DOOR_STYLE)).isEqualTo(door);
            harness.waitUntil(() -> x(harness, SprintFinishBoard.DOOR_STYLE) != door, START, "the doors to open");
            assertThat(x(harness, SprintFinishBoard.DOOR_STYLE)).isEqualTo(door + width + 500);
            assertThat(switchOn(harness)).isTrue();

            harness.lookAway();
            harness.waitUntil(() -> opacity(harness, SprintFinishBoard.GAUGE_STYLE) == 0, START, "the gauge to hide");
        }
    }

    @Test
    void theHelperOpensTheDoorsWithZAndHoldsTheDogWithA() {
        try (GameHarness harness = GameHarness.launch(SprintFinishMouseGame.class, SprintFinishVariant.LEVEL_4,
            FAST)) {
            double width = FxToolkit.call(() -> harness.context().widthProperty().get());
            double door = x(harness, SprintFinishBoard.DOOR_STYLE);
            double cat = x(harness, SprintFinishBoard.CAT_STYLE);
            harness.waitUntil(() -> x(harness, SprintFinishBoard.CAT_STYLE) != cat, START, "the race to start");

            key(harness, KeyEvent.KEY_PRESSED, KeyCode.Z);
            harness.waitUntil(() -> x(harness, SprintFinishBoard.DOOR_STYLE) == door + width + 500, START,
                "the doors to open");
            // Cat following the pointer: the gauge hides as soon as it is full.
            assertThat(opacity(harness, SprintFinishBoard.GAUGE_STYLE)).isZero();
            key(harness, KeyEvent.KEY_RELEASED, KeyCode.Z);

            key(harness, KeyEvent.KEY_PRESSED, KeyCode.A);
            double held = nearestDogX(harness);
            harness.waitFor(Duration.ofMillis(300));
            assertThat(nearestDogX(harness)).isEqualTo(held);
            key(harness, KeyEvent.KEY_RELEASED, KeyCode.A);
        }
    }

    @Test
    void theCatFollowingTheGazeWinsWhenTheHelperHoldsTheDog() {
        try (GameHarness harness = GameHarness.launch(SprintFinishMouseGame.class, SprintFinishVariant.LEVEL_1,
            FAST)) {
            double cat = x(harness, SprintFinishBoard.CAT_STYLE);
            harness.waitUntil(() -> x(harness, SprintFinishBoard.CAT_STYLE) != cat, START, "the race to start");
            key(harness, KeyEvent.KEY_PRESSED, KeyCode.A);
            double[] bowl = centre(harness, SprintFinishBoard.BOWL_STYLE);
            harness.fixatePoint(node -> node.getStyleClass().contains(SprintFinishBoard.BACKGROUND_STYLE), bowl[0],
                bowl[1], Duration.ofMillis(500));
            // The cat keeps running to the last point looked at.
            harness.waitUntil(() -> harness.goalsReached() == 1, START, "the cat to reach its bowl");
            harness.lookAway();
            key(harness, KeyEvent.KEY_RELEASED, KeyCode.A);
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(harness.ended()).isFalse();
        }
    }

    /** The level drawn matches the v1 layout of {@link Courses}, with its pictures. */
    private static void assertCourse(GameHarness harness, SprintFinishVariant variant) {
        Race race = course(harness, variant);
        int doors = race.switches().stream().mapToInt(each -> each.doors().size()).sum();
        assertThat(count(harness, SprintFinishBoard.CAT_STYLE)).isEqualTo(1);
        assertThat(count(harness, SprintFinishBoard.BOWL_STYLE)).isEqualTo(1);
        assertThat(count(harness, SprintFinishBoard.DOG_STYLE)).isEqualTo(race.dogs().size());
        assertThat(count(harness, SprintFinishBoard.SWITCH_STYLE)).isEqualTo(race.switches().size());
        assertThat(count(harness, SprintFinishBoard.GAUGE_STYLE)).isEqualTo(race.switches().size());
        assertThat(count(harness, SprintFinishBoard.DOOR_STYLE)).isEqualTo(doors);
        assertThat(count(harness, SprintFinishBoard.WALL_STYLE)).isEqualTo(race.walls().size());
        assertThat(count(harness, SprintFinishBoard.MOVING_WALL_STYLE)).isEqualTo(race.movingWalls().size());
        assertThat(count(harness, SprintFinishBoard.BORDER_STYLE)).isEqualTo(4);
        assertThat(picturesLoaded(harness)).isTrue();
    }

    private static Race course(GameHarness harness, SprintFinishVariant variant) {
        return FxToolkit.call(() -> Courses.build(variant.level(), harness.context().widthProperty().get(),
            harness.context().heightProperty().get(), false, Duration.ofSeconds(1), new KeyLatch(),
            new Race.Listener() {
                @Override
                public void won() {
                }

                @Override
                public void lost() {
                }
            }, 0));
    }

    /** Index of a dog that runs in the first frames of the race, the cat going left (pure simulation). */
    private static int runningDog(GameHarness harness, SprintFinishVariant variant) {
        Race race = course(harness, variant);
        race.catKeyPressed(Direction.LEFT);
        double[] start = race.dogs().stream().mapToDouble(dog -> dog.box().x()).toArray();
        long now = 0;
        for (int frame = 0; frame < 220 && !race.ended(); frame++) {
            now += 16_666_667L;
            race.frame(now);
        }
        for (int i = 0; i < start.length; i++) {
            if (race.dogs().get(i).box().x() != start[i]) {
                return i;
            }
        }
        throw new AssertionError("No dog runs in level " + variant.level());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static void key(GameHarness harness, EventType<KeyEvent> type, KeyCode code) {
        FxToolkit.run(() -> {
            Scene scene = harness.context().root().getScene();
            Event.fireEvent(scene, new KeyEvent(type, "", "", code, false, false, false, false));
        });
    }

    private static int count(GameHarness harness, String style) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(style)).count());
    }

    private static Node first(GameHarness harness, String style) {
        return harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(style)).findFirst()
            .orElseThrow(() -> new AssertionError("No " + style));
    }

    private static double x(GameHarness harness, String style) {
        return FxToolkit.call(() -> first(harness, style).getBoundsInParent().getMinX());
    }

    private static double xOf(GameHarness harness, String id) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id).getBoundsInParent().getMinX());
    }

    private static double opacity(GameHarness harness, String style) {
        return FxToolkit.call(() -> first(harness, style).getOpacity());
    }

    private static double[] centre(GameHarness harness, String style) {
        return FxToolkit.call(() -> {
            var bounds = first(harness, style).getBoundsInParent();
            return new double[] {bounds.getCenterX(), bounds.getCenterY()};
        });
    }

    private static boolean switchOn(GameHarness harness) {
        return FxToolkit.call(() -> {
            Rectangle button = (Rectangle) first(harness, SprintFinishBoard.SWITCH_STYLE);
            return button.getFill() instanceof ImagePattern pattern && pattern.getImage().getUrl() != null
                && pattern.getImage().getUrl().endsWith("pushButtonOn.png");
        });
    }

    /** x of the dog nearest to the cat (top-left corners, as v1). */
    private static double nearestDogX(GameHarness harness) {
        return FxToolkit.call(() -> {
            Node cat = first(harness, SprintFinishBoard.CAT_STYLE);
            double best = Double.MAX_VALUE;
            double found = Double.NaN;
            for (Node node : harness.context().root().getChildren()) {
                if (node.getStyleClass().contains(SprintFinishBoard.DOG_STYLE)) {
                    double distance = Math.hypot(node.getBoundsInParent().getMinX() - cat.getBoundsInParent().getMinX(),
                        node.getBoundsInParent().getMinY() - cat.getBoundsInParent().getMinY());
                    if (distance < best) {
                        best = distance;
                        found = node.getBoundsInParent().getMinX();
                    }
                }
            }
            return found;
        });
    }

    private static boolean picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().getChildren().stream()
            .filter(node -> node instanceof Rectangle shape && shape.getFill() instanceof ImagePattern)
            .map(node -> ((ImagePattern) ((Rectangle) node).getFill()).getImage())
            .allMatch(image -> image != null && !image.isError() && image.getWidth() > 0));
    }
}
