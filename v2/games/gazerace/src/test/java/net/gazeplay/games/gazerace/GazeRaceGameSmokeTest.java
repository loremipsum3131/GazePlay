package net.gazeplay.games.gazerace;

import javafx.scene.Node;
import javafx.scene.control.Label;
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
 * Drives the player's car with a simulated gaze to the strip between the two lanes of cars (1280 x 800 window),
 * where it survives: cars come, a goal every 3 s. Then checks that nothing leaks.
 */
@Tag("fx")
class GazeRaceGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    /** 181 frames for the first goal: about 3 s, generous under load. */
    private static final Duration PLAY = Duration.ofSeconds(30);

    @ParameterizedTest
    @EnumSource(GazeRaceVariant.class)
    void theCarDrivesToTheGazeAndScores(GazeRaceVariant variant) {
        try (GameHarness harness = GameHarness.launch(GazeRaceGame.class, variant, SETTINGS)) {
            assertThat(score(harness)).isEqualTo("Score : 0");
            // Centre of the player once between the lanes (its picture: 125 x 75 or 75 x 125).
            double x = variant == GazeRaceVariant.HORIZONTAL ? 362.5 : 652.5;
            double y = variant == GazeRaceVariant.HORIZONTAL ? 412.5 : 362.5;
            harness.fixatePoint(node -> node.getStyleClass().contains(GazeRaceGame.BACKGROUND_STYLE), x, y,
                Duration.ofMillis(100));
            harness.waitUntil(() -> centred(harness, x, y), PLAY, "the car to drive to the gaze");
            harness.waitUntil(() -> count(harness, GazeRaceGame.CAR_STYLE) > 0, PLAY, "other cars");
            harness.waitUntil(() -> harness.goalsReached() > 0, PLAY, "a goal");
            harness.waitUntil(() -> !score(harness).equals("Score : 0"), PLAY, "the score to show");
            harness.lookAway();
        }
    }

    private static boolean centred(GameHarness harness, double x, double y) {
        return FxToolkit.call(() -> {
            Rectangle player = (Rectangle) first(harness, GazeRaceGame.PLAYER_STYLE);
            return Math.abs(player.getX() + player.getWidth() / 2 - x) < 7
                && Math.abs(player.getY() + player.getHeight() / 2 - y) < 7;
        });
    }

    private static String score(GameHarness harness) {
        return FxToolkit.call(() -> ((Label) first(harness, GazeRaceGame.SCORE_STYLE)).getText());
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
