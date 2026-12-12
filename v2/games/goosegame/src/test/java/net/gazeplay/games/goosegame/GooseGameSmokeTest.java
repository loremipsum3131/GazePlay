package net.gazeplay.games.goosegame;

import javafx.scene.image.ImageView;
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
 * Plays the game of the goose for real with a simulated gaze, for every number of players, then checks that nothing
 * leaks. The display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class GooseGameSmokeTest {

    /** Animation speed 4: the turn indicator lasts 0.75 s, a step 125 ms. */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 4, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    /** v1 button: 300 ms, then the fixation. */
    private static final Duration FIXATION = Duration.ofMillis(900);
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @ParameterizedTest
    @EnumSource(GooseVariant.class)
    void rollingMovesThePlayersInTurn(GooseVariant variant) {
        try (GameHarness harness = GameHarness.launch(GooseGame.class, variant, FAST)) {
            assertThat(pawns(harness)).isEqualTo(variant.players());
            assertThat(messages(harness)).isPositive();
            // As in v1, the button is shown (and armed) from the start, but the end of the turn indicator puts it
            // back in place: a roll during the indicator would show it again. Wait for the indicator first.
            harness.waitUntil(() -> turnIndicatorInCorner(harness), TIMEOUT, "the turn indicator");
            harness.waitUntil(() -> rollButtonShown(harness), TIMEOUT, "the roll button");
            double[] start = position(harness, 1);

            harness.fixate(node -> node.getStyleClass().contains(GooseGame.ROLL_STYLE), FIXATION);
            harness.lookAway();
            assertThat(rollButtonShown(harness)).isFalse();
            // Two dice: from 2 to 12 squares, counted as goals.
            harness.waitUntil(() -> harness.goalsReached() > 0, TIMEOUT, "the dice");
            assertThat(harness.goalsReached()).isBetween(2, 12);
            harness.waitUntil(() -> rollButtonShown(harness), TIMEOUT, "the next turn");
            assertThat(position(harness, 1)).isNotEqualTo(start);
            assertThat(harness.ended()).isFalse();
        }
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int pawns(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + GooseGame.PAWN_STYLE).size());
    }

    private static int messages(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + GooseGame.MESSAGE_STYLE).size());
    }

    private static boolean rollButtonShown(GameHarness harness) {
        return FxToolkit.call(() -> {
            javafx.scene.Node button = harness.context().root().lookup("." + GooseGame.ROLL_STYLE);
            return button.getLayoutY() < harness.context().heightProperty().get();
        });
    }

    /**
     * The end of the v1 turn indicator: back to scale 1 in the top right corner. Within half a pixel, which only
     * the last frame reaches (a frame moves it by tens of pixels at speed 4), the one that ends it.
     */
    private static boolean turnIndicatorInCorner(GameHarness harness) {
        return FxToolkit.call(() -> {
            javafx.scene.Node indicator = harness.context().root().lookup("." + GooseGame.TURN_STYLE);
            double width = harness.context().widthProperty().get();
            return Math.abs(indicator.getScaleX() - 1) < 1e-3 && Math.abs(indicator.getLayoutY() - width / 25) < 0.5;
        });
    }

    private static double[] position(GameHarness harness, int player) {
        return FxToolkit.call(() -> {
            ImageView pawn = (ImageView) harness.context().root().lookup("#" + GooseGame.PAWN_STYLE + "-" + player);
            return new double[] {pawn.getX(), pawn.getY()};
        });
    }
}
