package net.gazeplay.games.cassebrique;

import javafx.scene.Node;
import javafx.scene.shape.Circle;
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
 * Plays each wall in a 1280 x 800 window: the bar follows the gaze, the ball waits on it, then is served
 * (5 s after the start) and breaks a brick. Then checks that nothing leaks.
 */
@Tag("fx")
class CasseBriqueGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration PLAY = Duration.ofSeconds(30);
    private static final double BAR_WIDTH = 1280 / 2.5;

    @ParameterizedTest
    @EnumSource(CasseBriqueVariant.class)
    void theBarFollowsTheGazeAndTheBallBreaksBricks(CasseBriqueVariant variant) {
        try (GameHarness harness = GameHarness.launch(CasseBriqueGame.class, variant, SETTINGS)) {
            int bricks = count(harness);
            assertThat(bricks).isPositive();
            assertThat(barX(harness)).isEqualTo(640 - BAR_WIDTH / 2);

            look(harness, 300);
            harness.waitUntil(() -> Math.abs(barX(harness) - (300 - BAR_WIDTH / 2)) < 0.5, PLAY, "the bar to move");
            // Waiting on the bar, the ball follows it.
            harness.waitUntil(() -> Math.abs(ballX(harness) - 300) < 0.5, PLAY, "the ball to follow the bar");
            assertThat(harness.goalsReached()).isZero();

            // Back under the middle: once served, the ball bounces straight up into the wall.
            look(harness, 641);
            harness.waitUntil(() -> harness.goalsReached() > 0, PLAY, "a brick to break");
            assertThat(count(harness)).isEqualTo(bricks - harness.goalsReached());
            harness.lookAway();
        }
    }

    private static void look(GameHarness harness, double x) {
        harness.fixatePoint(node -> node.getStyleClass().contains(CasseBriqueGame.AREA_STYLE), x, 700,
            Duration.ofMillis(100));
    }

    private static double barX(GameHarness harness) {
        return FxToolkit.call(() -> ((Rectangle) first(harness, CasseBriqueGame.BAR_STYLE)).getX());
    }

    private static double ballX(GameHarness harness) {
        return FxToolkit.call(() -> ((Circle) first(harness, CasseBriqueGame.BALL_STYLE)).getCenterX());
    }

    private static Node first(GameHarness harness, String style) {
        return harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(style)).findFirst()
            .orElseThrow(() -> new AssertionError("No " + style));
    }

    private static int count(GameHarness harness) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(CasseBriqueGame.BRICK_STYLE)).count());
    }
}
