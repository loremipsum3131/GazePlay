package net.gazeplay.games.follow;

import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays each maze with a simulated gaze resting on places of the floor (1280 x 800 window: cells of 40 x 44.4
 * pixels, the player in the middle), then checks that nothing leaks.
 */
@Tag("fx")
class FollowGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    /** 4 pixels per frame: about 240 pixels per second, generous under load. */
    private static final Duration WALK = Duration.ofSeconds(30);
    private static final double CELL_WIDTH = 1280.0 / 32;
    private static final double CELL_HEIGHT = 800.0 / 18;

    @Test
    void theKeyOpensTheJailAndTheRubyWins() {
        try (GameHarness harness = GameHarness.launch(FollowGame.class, FollowVariant.FKEYEASY, SETTINGS)) {
            lookAtCell(harness, 28.5, 3.5);
            harness.waitUntil(() -> harness.goalsReached() == 1, WALK, "the key to be picked up");
            harness.waitUntil(() -> count(harness, "follow-jail-bar") == 0, WALK, "the jail to open");
            assertThat(count(harness, "follow-key")).isZero();

            lookAtCell(harness, 8.5, 12.5);
            harness.waitUntil(() -> near(harness, 8.5 * CELL_WIDTH, 12.5 * CELL_HEIGHT), WALK, "the player to walk");
            lookAtCell(harness, 3.5, 12.5);
            harness.waitUntil(() -> harness.goalsReached() == 2, WALK, "the ruby to be picked up");
            assertThat(count(harness, "follow-ruby")).isZero();
            harness.lookAway();
        }
    }

    @Test
    void thePlayerWalksToThePointLookedAt() {
        try (GameHarness harness = GameHarness.launch(FollowGame.class, FollowVariant.FKEY, SETTINGS)) {
            double start = playerX(harness);
            lookAtCell(harness, 12.5, 9);
            // The pointer shows the point looked at (v1: its top-left corner).
            harness.waitUntil(() -> Math.abs(FxToolkit.call(() -> pointer(harness).getX()) - 12.5 * CELL_WIDTH) < 1,
                WALK, "the pointer to show the gaze");
            harness.waitUntil(() -> near(harness, 12.5 * CELL_WIDTH, 9 * CELL_HEIGHT), WALK, "the player to walk");
            assertThat(playerX(harness)).isLessThan(start);
            assertThat(harness.goalsReached()).isZero();
            harness.lookAway();
        }
    }

    @Test
    void walkingOverCoinsPicksThemUp() {
        try (GameHarness harness = GameHarness.launch(FollowGame.class, FollowVariant.FCOIN, SETTINGS)) {
            int coins = count(harness, "follow-coin");
            lookAtCell(harness, 16.25, 13.5);
            harness.waitUntil(() -> harness.goalsReached() >= 2, WALK, "coins to be picked up");
            assertThat(count(harness, "follow-coin")).isLessThan(coins - 1);
            harness.lookAway();
        }
    }

    /** Looks at the point (column, row) of the floor, in cells, then looks nowhere else. */
    private static void lookAtCell(GameHarness harness, double column, double row) {
        harness.fixatePoint(node -> node.getStyleClass().contains(FollowGame.SLAB_STYLE), column * CELL_WIDTH,
            row * CELL_HEIGHT, Duration.ofMillis(150));
    }

    private static boolean near(GameHarness harness, double x, double y) {
        return FxToolkit.call(() -> {
            Rectangle player = player(harness);
            double centreX = player.getX() + player.getWidth() / 2;
            double centreY = player.getY() + player.getHeight() / 2;
            return Math.abs(centreX - x) < 1 && Math.abs(centreY - y) < 1;
        });
    }

    private static double playerX(GameHarness harness) {
        return FxToolkit.call(() -> player(harness).getX());
    }

    private static Rectangle player(GameHarness harness) {
        return (Rectangle) first(harness, FollowGame.PLAYER_STYLE);
    }

    private static Rectangle pointer(GameHarness harness) {
        return (Rectangle) first(harness, FollowGame.POINTER_STYLE);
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
