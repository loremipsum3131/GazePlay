package net.gazeplay.games.connect4;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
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
 * Plays Connect 4 for real with a simulated gaze, for both variants, then checks that nothing leaks. The display's
 * pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class Connect4GameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Test
    void thePlayerPlaysThenTheComputer() {
        try (GameHarness harness = GameHarness.launch(Connect4Game.class, Connect4Variant.PLAYER_START, FAST)) {
            assertThat(enabledColumns(harness)).isEqualTo(7);
            assertThat(tokens(harness, Color.WHITE)).isEqualTo(42);
            assertThat(currentPlayer(harness)).isEqualTo(Color.RED);

            harness.fixate(node -> isColumn(node, 3), FIXATION);
            harness.lookAway();
            // The computer's turn: no column can be chosen.
            assertThat(enabledColumns(harness)).isZero();
            assertThat(currentPlayer(harness)).isEqualTo(Color.YELLOW);
            harness.waitUntil(() -> Color.RED.equals(cell(harness, 3, 5)), TIMEOUT, "the red token to land");
            harness.fixate(node -> isColumn(node, 0), FIXATION);
            harness.lookAway();
            assertThat(tokens(harness, Color.RED)).isEqualTo(1);

            harness.waitUntil(() -> tokens(harness, Color.YELLOW) == 1, TIMEOUT, "the computer to play");
            assertThat(enabledColumns(harness)).isEqualTo(7);
            assertThat(currentPlayer(harness)).isEqualTo(Color.RED);
        }
    }

    @Test
    void theComputerPlaysFirst() {
        try (GameHarness harness = GameHarness.launch(Connect4Game.class, Connect4Variant.AI_START, FAST)) {
            harness.waitUntil(() -> tokens(harness, Color.YELLOW) == 1, TIMEOUT, "the computer's token");
            assertThat(enabledColumns(harness)).isEqualTo(7);
            assertThat(currentPlayer(harness)).isEqualTo(Color.RED);
        }
    }

    /**
     * Guardian review: as in v1, a gaze that stays on a column during the computer's turn does not play when the
     * turn comes back; it has to leave and come back.
     */
    @Test
    void aGazeStayingOnAColumnDuringTheComputersTurnDoesNotPlay() {
        try (GameHarness harness = GameHarness.launch(Connect4Game.class, Connect4Variant.PLAYER_START, FAST)) {
            harness.fixate(node -> isColumn(node, 3), FIXATION);
            // The computer's turn: the gaze moves to column 6 at once and stays there while the computer thinks.
            harness.fixate(node -> isColumn(node, 6), Duration.ofMillis(100));
            assertThat(tokens(harness, Color.YELLOW)).isZero();
            harness.waitUntil(() -> tokens(harness, Color.YELLOW) == 1, TIMEOUT, "the computer's token");
            harness.fixate(node -> isColumn(node, 6), FIXATION);
            assertThat(tokens(harness, Color.RED)).isEqualTo(1);
            assertThat(gaugeShown(harness)).isFalse();
            harness.lookAway();
            // Leaving and coming back plays.
            harness.fixate(node -> isColumn(node, 6), FIXATION);
            harness.lookAway();
            harness.waitUntil(() -> tokens(harness, Color.RED) == 2, TIMEOUT, "the second red token");
        }
    }

    @Test
    void aShortGlanceDoesNothing() {
        try (GameHarness harness = GameHarness.launch(Connect4Game.class, Connect4Variant.PLAYER_START, FAST)) {
            harness.fixate(node -> isColumn(node, 1), Duration.ofMillis(200));
            assertThat(gaugeShown(harness)).isTrue();
            harness.lookAway();
            assertThat(gaugeShown(harness)).isFalse();
            assertThat(enabledColumns(harness)).isEqualTo(7);
            assertThat(tokens(harness, Color.WHITE)).isEqualTo(42);
        }
    }

    @Test
    void aGameEndsWithTheWinTransitionThenAnEmptyGrid() {
        try (GameHarness harness = GameHarness.launch(Connect4Game.class, Connect4Variant.AI_START, FAST)) {
            boolean restarted = false;
            for (int move = 0; move < 21 && !restarted; move++) {
                harness.waitUntil(() -> enabledColumns(harness) > 0, TIMEOUT, "the player's turn");
                if (tokens(harness, Color.WHITE) == 42) {
                    restarted = true;
                } else {
                    int column = firstEnabledColumn(harness, 3);
                    harness.fixate(node -> isColumn(node, column), FIXATION);
                    harness.lookAway();
                }
            }
            if (!restarted) {
                harness.waitUntil(() -> tokens(harness, Color.WHITE) == 42, TIMEOUT, "a new game");
            }
            // After the win transition, the player plays first.
            harness.waitUntil(() -> enabledColumns(harness) == 7, TIMEOUT, "the player's turn");
            assertThat(currentPlayer(harness)).isEqualTo(Color.RED);
            assertThat(harness.ended()).isFalse();
        }
    }

    private static boolean isColumn(Node node, int column) {
        return (Connect4Game.COLUMN_STYLE + "-" + column).equals(node.getId());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int enabledColumns(GameHarness harness) {
        return FxToolkit.call(() -> {
            int enabled = 0;
            for (int column = 0; column < 7; column++) {
                if (playable(harness, column)) {
                    enabled++;
                }
            }
            return enabled;
        });
    }

    private static int firstEnabledColumn(GameHarness harness, int preferred) {
        return FxToolkit.call(() -> {
            for (int i = 0; i < 7; i++) {
                int column = (preferred + i) % 7;
                if (playable(harness, column)) {
                    return column;
                }
            }
            throw new AssertionError("no column to play");
        });
    }

    private static boolean playable(GameHarness harness, int column) {
        return harness.context().root().lookup("#" + Connect4Game.COLUMN_STYLE + "-" + column).getStyleClass()
            .contains(Connect4Game.PLAYABLE_STYLE);
    }

    private static Object cell(GameHarness harness, int column, int row) {
        return FxToolkit.call(() -> ((Circle) harness.context().root()
            .lookup("#" + Connect4Game.CELL_STYLE + "-" + column + "-" + row)).getFill());
    }

    private static int tokens(GameHarness harness, Color color) {
        return FxToolkit.call(() -> count(harness.context().root(), color));
    }

    private static int count(Node node, Color color) {
        int found = node.getStyleClass().contains(Connect4Game.CELL_STYLE) && color.equals(((Circle) node).getFill())
            ? 1 : 0;
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found += count(child, color);
            }
        }
        return found;
    }

    private static Object currentPlayer(GameHarness harness) {
        return FxToolkit.call(() -> ((Circle) harness.context().root()
            .lookup("." + Connect4Game.CURRENT_PLAYER_STYLE)).getFill());
    }

    private static boolean gaugeShown(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + Connect4Game.GAUGE_STYLE).stream()
            .anyMatch(gauge -> gauge.getOpacity() > 0));
    }
}
