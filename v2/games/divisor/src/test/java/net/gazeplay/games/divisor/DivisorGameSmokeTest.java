package net.gazeplay.games.divisor;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.paint.ImagePattern;
import javafx.scene.robot.Robot;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;
import net.gazeplay.games.divisor.logic.Division;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Locale;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/** Plays Divisor and Rabbits for real with a simulated gaze, then checks that nothing leaks. */
@Tag("fx")
class DivisorGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration GLANCE = Duration.ofMillis(150);

    private static boolean isTarget(Node node) {
        return node.getStyleClass().contains(DivisorBoard.TARGET_STYLE);
    }

    private static Class<? extends Game<NoVariant>> game(boolean rabbits) {
        return rabbits ? RabbitsGame.class : DivisorGame.class;
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aGlanceSplitsTheTargetAndTheChildrenWaitBeforeReacting(boolean rabbits) {
        try (GameHarness harness = GameHarness.launch(game(rabbits), NoVariant.DEFAULT, FAST)) {
            parkPointer(harness);
            assertThat(count(harness, DivisorGameSmokeTest::isTarget)).isEqualTo(1);
            assertThat(picturesLoaded(harness)).isTrue();
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(Division.TOTAL_TARGETS);

            // No fixation needed: the target is hit as soon as the gaze touches it (v1).
            harness.fixate(DivisorGameSmokeTest::isTarget, Duration.ofMillis(30));
            // v1: the two halves ignore the gaze for 0.6 s.
            harness.fixate(DivisorGameSmokeTest::isTarget, Duration.ofMillis(100));
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(count(harness, DivisorGameSmokeTest::isTarget)).isEqualTo(Division.CHILDREN);
            assertThat(picturesLoaded(harness)).isTrue();

            harness.lookAway();
            harness.waitFor(Duration.ofMillis(600));
            harness.fixate(DivisorGameSmokeTest::isTarget, GLANCE);
            assertThat(harness.goalsReached()).isEqualTo(2);
            assertThat(count(harness, DivisorGameSmokeTest::isTarget)).isEqualTo(3);
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void hittingTheFifteenTargetsShowsTheTimeAndEndsTheRound(boolean rabbits) {
        try (GameHarness harness = GameHarness.launch(game(rabbits), NoVariant.DEFAULT, FAST)) {
            parkPointer(harness);
            for (int i = 0; i < 300 && harness.goalsReached() < Division.TOTAL_TARGETS; i++) {
                harness.fixate(DivisorGameSmokeTest::isTarget, GLANCE);
            }
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(Division.TOTAL_TARGETS);
            assertThat(count(harness, DivisorGameSmokeTest::isTarget)).isZero();
            assertThat(count(harness, node -> node.getStyleClass().contains(DivisorBoard.SCORE_STYLE))).isEqualTo(1);
            assertThat(scoreText(harness)).matches("Score : \\d+s");

            // Win transition (about 7 s), then the end of the round.
            for (int i = 0; i < 100 && !harness.ended(); i++) {
                harness.waitFor(Duration.ofMillis(200));
            }
            assertThat(harness.ended()).isTrue();
        }
    }

    @Test
    void rabbitsPlayOnAMeadowAndDivisorHasNoBackground() {
        try (GameHarness harness = GameHarness.launch(RabbitsGame.class, NoVariant.DEFAULT, FAST)) {
            assertThat(count(harness, DivisorGameSmokeTest::isBackground)).isEqualTo(1);
        }
        Settings noBackground = new Settings(Duration.ofMillis(400), 1, 0, 0, false, BackgroundStyle.DARK, 100,
            Locale.ENGLISH);
        try (GameHarness harness = GameHarness.launch(RabbitsGame.class, NoVariant.DEFAULT, noBackground)) {
            assertThat(count(harness, DivisorGameSmokeTest::isBackground)).isZero();
        }
        try (GameHarness harness = GameHarness.launch(DivisorGame.class, NoVariant.DEFAULT, FAST)) {
            assertThat(count(harness, DivisorGameSmokeTest::isBackground)).isZero();
        }
    }

    private static boolean isBackground(Node node) {
        return node instanceof Rectangle rectangle && rectangle.getFill() instanceof ImagePattern pattern
            && !pattern.getImage().isError();
    }

    /**
     * The mouse is a gaze channel (v1 and v2): a target bouncing under the real pointer of the test display would
     * be hit. Parks it outside the game window.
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

    private static boolean picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().getChildren().stream()
            .filter(DivisorGameSmokeTest::isTarget)
            .allMatch(node -> ((Circle) node).getFill() instanceof ImagePattern pattern
                && !pattern.getImage().isError()));
    }

    private static String scoreText(GameHarness harness) {
        Node score = harness.find(node -> node.getStyleClass().contains(DivisorBoard.SCORE_STYLE));
        return FxToolkit.call(() -> ((Label) score).getText());
    }
}
