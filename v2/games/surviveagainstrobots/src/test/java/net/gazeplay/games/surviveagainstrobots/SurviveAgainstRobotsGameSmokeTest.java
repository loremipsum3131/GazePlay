package net.gazeplay.games.surviveagainstrobots;

import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays both games (1280 x 800 window): the keyboard player moves with an arrow key, the gaze player towards the
 * point looked at; both shoot, a robot comes, the score shows. Then checks that nothing leaks (keyboard
 * included).
 */
@Tag("fx")
class SurviveAgainstRobotsGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration PLAY = Duration.ofSeconds(30);

    @ParameterizedTest
    @EnumSource(SurviveAgainstRobotsVariant.class)
    void theArrowKeysMoveThePlayer(SurviveAgainstRobotsVariant variant) {
        try (GameHarness harness = GameHarness.launch(SurviveAgainstRobotsGame.class, variant, SETTINGS)) {
            harness.waitUntil(() -> score(harness).equals("Score : 0"), PLAY, "the score");
            key(harness, KeyEvent.KEY_PRESSED, KeyCode.DOWN);
            harness.waitUntil(() -> playerY(harness) > 520, PLAY, "the player to move down");
            if (!variant.automatic()) {
                // Shoots downwards while going down.
                harness.waitUntil(() -> count(harness, ArenaBoard.BULLET_STYLE) > 0, PLAY, "a bullet");
            }
            key(harness, KeyEvent.KEY_RELEASED, KeyCode.DOWN);
            double stopped = playerY(harness);
            harness.waitFor(Duration.ofMillis(200));
            assertThat(playerY(harness)).isEqualTo(stopped);
            harness.waitUntil(() -> count(harness, ArenaBoard.ROBOT_STYLE) > 0, PLAY, "a robot");
            if (variant.automatic()) {
                harness.waitUntil(() -> count(harness, ArenaBoard.BULLET_STYLE) > 0, PLAY, "a bullet at the robot");
            }
        }
    }

    @ParameterizedTest
    @EnumSource(SurviveAgainstRobotsMouseVariant.class)
    void thePlayerGoesToTheGaze(SurviveAgainstRobotsMouseVariant variant) {
        try (GameHarness harness = GameHarness.launch(SurviveAgainstRobotsMouseGame.class, variant, SETTINGS)) {
            // Centre of the player (100 x 85) at (850, 542.5): 300 pixels to the right.
            harness.fixatePoint(node -> node.getStyleClass().contains(ArenaBoard.BACKGROUND_STYLE), 850, 542.5,
                Duration.ofMillis(100));
            harness.waitUntil(() -> Math.abs(playerX(harness) - 800) < 5, PLAY, "the player to reach the gaze");
            harness.waitUntil(() -> count(harness, ArenaBoard.ROBOT_STYLE) > 0, PLAY, "a robot");
            harness.waitUntil(() -> count(harness, ArenaBoard.BULLET_STYLE) > 0, PLAY, "a bullet");
            harness.lookAway();
        }
    }

    private static void key(GameHarness harness, EventType<KeyEvent> type, KeyCode code) {
        FxToolkit.run(() -> {
            Scene scene = harness.context().root().getScene();
            Event.fireEvent(scene, new KeyEvent(type, "", "", code, false, false, false, false));
        });
    }

    private static double playerX(GameHarness harness) {
        return FxToolkit.call(() -> ((Rectangle) first(harness, ArenaBoard.PLAYER_STYLE)).getX());
    }

    private static double playerY(GameHarness harness) {
        return FxToolkit.call(() -> ((Rectangle) first(harness, ArenaBoard.PLAYER_STYLE)).getY());
    }

    private static String score(GameHarness harness) {
        return FxToolkit.call(() -> ((Label) first(harness, ArenaBoard.SCORE_STYLE)).getText());
    }

    private static Node first(GameHarness harness, String style) {
        return harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(style)).findFirst()
            .orElseThrow(() -> new AssertionError("No " + style));
    }

    private static int count(GameHarness harness, String style) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(style)).count());
    }
}
