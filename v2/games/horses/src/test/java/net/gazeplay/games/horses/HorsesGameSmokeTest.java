package net.gazeplay.games.horses;

import javafx.scene.Node;
import javafx.scene.Parent;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays the two horses games for real with a simulated gaze, then checks that nothing leaks. The display's pointer
 * (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class HorsesGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    /** v1 button: 300 ms, then the fixation. */
    private static final Duration FIXATION = Duration.ofMillis(900);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @Test
    void simplified() {
        play(SimplifiedHorsesGame.class, HorsesVariant.PLAYERS_2, 1);
    }

    @Test
    void classic() {
        play(HorsesGame.class, HorsesVariant.PLAYERS_3, 4);
    }

    private static <V extends Enum<V>> void play(Class<? extends Game<V>> game, V variant, int pawnsPerTeam) {
        try (GameHarness harness = GameHarness.launch(game, variant, FAST)) {
            int players = ((HorsesVariant) variant).players();
            assertThat(count(harness, HorsesBoard.TEAM_STYLE, node -> true)).isEqualTo(4);
            assertThat(count(harness, HorsesBoard.MESSAGE_STYLE, node -> true)).isEqualTo(1);
            String[] teams = {"BLUE", "RED", "GREEN", "YELLOW"};
            for (int i = 0; i < players; i++) {
                String team = teams[i];
                harness.fixate(node -> (HorsesBoard.TEAM_STYLE + "-" + team).equals(node.getId()), FIXATION);
                harness.lookAway();
                assertThat(count(harness, HorsesBoard.PAWN_STYLE, node -> true)).isEqualTo((i + 1) * pawnsPerTeam);
            }
            // Every team is chosen: the corners go, the roll button comes.
            assertThat(count(harness, HorsesBoard.TEAM_STYLE, node -> true)).isZero();
            assertThat(rollButtonShown(harness)).isTrue();

            // Roll until a pawn may enter the track (a 6), then move it.
            boolean moved = false;
            for (int roll = 1; roll <= 15 && !moved; roll++) {
                harness.fixate(node -> node.getStyleClass().contains(HorsesBoard.ROLL_STYLE), FIXATION);
                harness.lookAway();
                assertThat(harness.goalsReached()).isEqualTo(roll);
                assertThat(rollButtonShown(harness)).isFalse();
                harness.waitUntil(() -> rollButtonShown(harness) || selectable(harness) > 0, TIMEOUT, "the die");
                if (selectable(harness) > 0) {
                    harness.fixate(node -> node.getStyleClass().contains(HorsesBoard.SELECTOR_STYLE)
                        && !node.isDisable() && node.getLayoutX() >= 0, FIXATION);
                    harness.lookAway();
                    assertThat(selectable(harness)).isZero();
                    // A 6: the pawn enters the track and the same team plays again.
                    harness.waitUntil(() -> rollButtonShown(harness), TIMEOUT, "the pawn to move");
                    moved = true;
                }
            }
            assertThat(harness.ended()).isFalse();
        }
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int count(GameHarness harness, String style, Predicate<Node> filter) {
        return FxToolkit.call(() -> count(harness.context().root(), style, filter));
    }

    private static int count(Node node, String style, Predicate<Node> filter) {
        int found = node.getStyleClass().contains(style) && filter.test(node) ? 1 : 0;
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found += count(child, style, filter);
            }
        }
        return found;
    }

    private static boolean rollButtonShown(GameHarness harness) {
        return count(harness, HorsesBoard.ROLL_STYLE, node -> node.getLayoutX() >= 0) == 1;
    }

    private static int selectable(GameHarness harness) {
        return count(harness, HorsesBoard.SELECTOR_STYLE, node -> !node.isDisable() && node.getLayoutX() >= 0);
    }
}
