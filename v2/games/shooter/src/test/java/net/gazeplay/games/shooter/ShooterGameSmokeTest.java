package net.gazeplay.games.shooter;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.robot.Robot;
import javafx.stage.Window;
import net.gazeplay.games.shooter.logic.Aim;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Locale;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Plays Shoot the Biboules and Shoot the Robots for real with a simulated gaze, then checks that nothing leaks. */
@Tag("fx")
class ShooterGameSmokeTest {

    private static final Settings NORMAL = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration GLANCE = Duration.ofMillis(60);

    private static Class<? extends Game<NoVariant>> game(boolean robots) {
        return robots ? RobotsGame.class : ShooterGame.class;
    }

    private static boolean isTarget(Node node) {
        return node.getStyleClass().contains(ShooterBoard.TARGET_STYLE);
    }

    /** A target in flight (a shot target fades out). */
    private static boolean isFlyingTarget(Node node) {
        return isTarget(node) && node.getOpacity() == 1;
    }

    private static boolean isBackground(Node node) {
        return node.getStyleClass().contains(ShooterBoard.BACKGROUND_STYLE);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void fiveTargetsLeaveTheCageAndAGlanceShootsThem(boolean robots) {
        try (GameHarness harness = GameHarness.launch(game(robots), NoVariant.DEFAULT, NORMAL)) {
            parkPointer(harness);
            assertThat(count(harness, ShooterGameSmokeTest::isTarget)).isZero();
            assertThat(scoreText(harness)).isEqualTo(robots ? "0" : scoreTextPrefix(harness) + "0");

            // v1: the targets appear after 1 s.
            harness.waitFor(Duration.ofMillis(1300));
            assertThat(count(harness, ShooterGameSmokeTest::isTarget)).isEqualTo(ShooterBoard.TARGETS);
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(ShooterBoard.TARGETS);

            // No fixation needed: a target is shot as soon as the gaze touches it (v1).
            harness.fixate(ShooterGameSmokeTest::isFlyingTarget, GLANCE);
            harness.lookAway();
            int shots = harness.goalsReached();
            assertThat(shots).isPositive();
            // v1 shows the score before the shot.
            assertThat(scoreText(harness)).isEqualTo((robots ? "" : scoreTextPrefix(harness)) + (shots - 1));

            // The shot target fades out in 0.5 s, then a new one leaves the cage: always five targets.
            harness.waitFor(Duration.ofMillis(700));
            assertThat(count(harness, ShooterGameSmokeTest::isTarget)).isEqualTo(ShooterBoard.TARGETS);
            assertThat(count(harness, ShooterGameSmokeTest::isFlyingTarget)).isEqualTo(ShooterBoard.TARGETS);
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(ShooterBoard.TARGETS + shots);

            harness.fixate(ShooterGameSmokeTest::isFlyingTarget, GLANCE);
            harness.lookAway();
            assertThat(harness.goalsReached()).isGreaterThan(shots);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theHandPointsAtTheGazeOnTheBackground(boolean robots) {
        try (GameHarness harness = GameHarness.launch(game(robots), NoVariant.DEFAULT, NORMAL)) {
            parkPointer(harness);
            // Before the targets appear: a quarter of the area right of and below the centre.
            harness.fixate(ShooterGameSmokeTest::isBackground, 0.5, 0.5, Duration.ofMillis(150));
            harness.lookAway();

            double width = harness.context().widthProperty().get();
            double height = harness.context().heightProperty().get();
            assertThat(handRotation(harness)).isCloseTo(Aim.angle(width * 0.75, height * 0.75, width, height),
                within(1.0));
            assertThat(harness.goalsReached()).isZero();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theCageMovesAndTargetsThatLeaveTheScreenAreReplaced(boolean robots) {
        Settings fast = new Settings(Duration.ofMillis(400), 20, 0, 0, true, BackgroundStyle.DARK, 100,
            Locale.ENGLISH);
        try (GameHarness harness = GameHarness.launch(game(robots), NoVariant.DEFAULT, fast)) {
            parkPointer(harness);
            assertThat(cageOffset(harness)).isZero();
            harness.waitFor(Duration.ofMillis(1800));

            // The cage moves at the start (v1 timer), whatever the animation speed.
            assertThat(cageOffset(harness)).isPositive();
            // At speed 20 a flight lasts 0.2 to 0.35 s: each target has left the screen and been replaced.
            assertThat(harness.context().stats().goalsToReach()).isGreaterThan(2 * ShooterBoard.TARGETS);
            assertThat(count(harness, ShooterGameSmokeTest::isTarget)).isEqualTo(ShooterBoard.TARGETS);
            assertThat(harness.goalsReached()).isZero();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theBackgroundFollowsTheSettings(boolean robots) {
        Settings light = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.LIGHT, 100,
            Locale.ENGLISH);
        try (GameHarness harness = GameHarness.launch(game(robots), NoVariant.DEFAULT, light)) {
            assertThat(backgroundOpacity(harness)).isEqualTo(0.5);
        }
        Settings none = new Settings(Duration.ofMillis(400), 1, 0, 0, false, BackgroundStyle.DARK, 100,
            Locale.ENGLISH);
        try (GameHarness harness = GameHarness.launch(game(robots), NoVariant.DEFAULT, none)) {
            // v1: still there (the hand follows the mouse on it), but invisible.
            assertThat(backgroundOpacity(harness)).isZero();
        }
        try (GameHarness harness = GameHarness.launch(game(robots), NoVariant.DEFAULT, NORMAL)) {
            assertThat(backgroundOpacity(harness)).isEqualTo(1);
            assertThat(picturesLoaded(harness)).isTrue();
        }
    }

    /**
     * The mouse is a gaze channel (v1 and v2): a target flying under the real pointer of the test display would
     * be shot. Parks it outside the game window.
     */
    private static void parkPointer(GameHarness harness) {
        FxToolkit.run(() -> {
            Window window = harness.context().root().getScene().getWindow();
            new Robot().mouseMove(window.getX() + window.getWidth() + 50, window.getY() + window.getHeight() + 50);
        });
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.
    private static int count(GameHarness harness, Predicate<Node> filter) {
        return FxToolkit.call(() -> count(harness.context().root(), filter));
    }

    private static int count(Node node, Predicate<Node> filter) {
        int found = filter.test(node) ? 1 : 0;
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found += count(child, filter);
            }
        }
        return found;
    }

    private static String scoreText(GameHarness harness) {
        Node score = harness.find(node -> node.getStyleClass().contains(ShooterBoard.SCORE_STYLE));
        return FxToolkit.call(() -> ((Label) score).getText());
    }

    /** The biboules' score is written under the date: everything up to "Score:". */
    private static String scoreTextPrefix(GameHarness harness) {
        String text = scoreText(harness);
        return text.substring(0, text.indexOf("Score:") + "Score:".length());
    }

    private static double handRotation(GameHarness harness) {
        Node hand = harness.find(node -> node.getStyleClass().contains(ShooterBoard.HAND_STYLE));
        return FxToolkit.call(hand::getRotate);
    }

    private static double cageOffset(GameHarness harness) {
        Node cage = harness.find(node -> node.getStyleClass().contains(ShooterBoard.CAGE_STYLE));
        return FxToolkit.call(() -> Math.abs(cage.getTranslateX()) + Math.abs(cage.getTranslateY()));
    }

    private static double backgroundOpacity(GameHarness harness) {
        Node background = harness.find(ShooterGameSmokeTest::isBackground);
        return FxToolkit.call(background::getOpacity);
    }

    private static boolean picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> allPicturesLoaded(harness.context().root()));
    }

    private static boolean allPicturesLoaded(Node node) {
        if (node instanceof javafx.scene.image.ImageView view && (view.getImage() == null || view.getImage().isError())) {
            return false;
        }
        if (node instanceof javafx.scene.shape.Rectangle rectangle
            && rectangle.getFill() instanceof javafx.scene.paint.ImagePattern pattern && pattern.getImage().isError()) {
            return false;
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                if (!allPicturesLoaded(child)) {
                    return false;
                }
            }
        }
        return true;
    }
}
