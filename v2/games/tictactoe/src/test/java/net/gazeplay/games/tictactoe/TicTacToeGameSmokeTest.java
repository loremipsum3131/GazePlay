package net.gazeplay.games.tictactoe;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.ImageView;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays tic-tac-toe for real with a simulated gaze (the eye tracker channel), for both variants, then checks that
 * nothing leaks. The display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class TicTacToeGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    /** v1 button: 300 ms, then the fixation. */
    private static final Duration FIXATION = Duration.ofMillis(900);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Test
    void twoPlayersTakeTurnsAndALineOfNoughtsWins() {
        try (GameHarness harness = GameHarness.launch(TicTacToeGame.class, TicTacToeVariant.TWO_PLAYERS, FAST)) {
            // v1 onGameStarted(2000): the mouse is ignored for 2 s (the game area is disabled), not the tracker.
            assertThat(rootDisabled(harness)).isTrue();
            play(harness, 0, 0);
            assertThat(mark(harness, 0, 0)).isEqualTo("crosse");
            assertThat(enabled(harness, 0, 0)).isFalse();
            play(harness, 1, 0);
            assertThat(mark(harness, 1, 0)).isEqualTo("nought");
            play(harness, 0, 1);
            play(harness, 1, 1);
            play(harness, 2, 2);
            play(harness, 1, 2);
            assertThat(harness.ended()).isFalse();
            assertThat(rootDisabled(harness)).isFalse();
            harness.waitUntil(harness::ended, TIMEOUT, "the end of the round");
        }
    }

    @Test
    void theComputerAnswersOneSecondLater() {
        try (GameHarness harness = GameHarness.launch(TicTacToeGame.class, TicTacToeVariant.VS_COMPUTER, FAST)) {
            play(harness, 1, 1);
            assertThat(mark(harness, 1, 1)).isEqualTo("crosse");
            // The computer thinks: no cell can be chosen.
            assertThat(enabledCount(harness)).isZero();
            harness.waitUntil(() -> enabledCount(harness) == 7, TIMEOUT, "the computer's move");
            // v1: the computer takes the top left cell when it is empty.
            assertThat(mark(harness, 0, 0)).isEqualTo("nought");
            play(harness, 0, 1);
            assertThat(mark(harness, 0, 1)).isEqualTo("crosse");
            harness.waitUntil(() -> enabledCount(harness) == 5, TIMEOUT, "the computer's second move");
            assertThat(harness.ended()).isFalse();
        }
    }

    @Test
    void aShortGlanceDoesNothing() {
        try (GameHarness harness = GameHarness.launch(TicTacToeGame.class, TicTacToeVariant.TWO_PLAYERS, FAST)) {
            harness.fixate(node -> isCell(node, 2, 0), Duration.ofMillis(550));
            harness.lookAway();
            assertThat(mark(harness, 2, 0)).isEqualTo("white");
            assertThat(enabledCount(harness)).isEqualTo(9);
        }
    }

    private static void play(GameHarness harness, int row, int column) {
        harness.fixate(node -> isCell(node, row, column), FIXATION);
        harness.lookAway();
    }

    private static boolean isCell(Node node, int row, int column) {
        return (TicTacToeGame.CELL_STYLE + "-" + row + "-" + column).equals(node.getId());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static String mark(GameHarness harness, int row, int column) {
        return FxToolkit.call(() -> {
            Parent cell = (Parent) harness.context().root()
                .lookup("#" + TicTacToeGame.CELL_STYLE + "-" + row + "-" + column);
            for (Node child : cell.getChildrenUnmodifiable()) {
                if (child instanceof ImageView view) {
                    String url = view.getImage().getUrl();
                    return url.substring(url.lastIndexOf('/') + 1, url.lastIndexOf('.'));
                }
            }
            return null;
        });
    }

    private static boolean enabled(GameHarness harness, int row, int column) {
        return FxToolkit.call(() -> !harness.context().root()
            .lookup("#" + TicTacToeGame.CELL_STYLE + "-" + row + "-" + column).isDisable());
    }

    private static int enabledCount(GameHarness harness) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(TicTacToeGame.CELL_STYLE) && !node.isDisable()).count());
    }

    private static boolean rootDisabled(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().isDisable());
    }
}
