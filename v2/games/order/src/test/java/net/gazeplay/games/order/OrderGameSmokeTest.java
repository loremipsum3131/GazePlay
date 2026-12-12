package net.gazeplay.games.order;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ProgressIndicator;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays Order for real with a simulated gaze, for every variant, then checks that nothing leaks. The display's
 * pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class OrderGameSmokeTest {

    /** Short fixation; animation speed 8: a target appears every 125 ms. */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 8, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @ParameterizedTest
    @EnumSource(OrderVariant.class)
    void targetsLookedAtInTheirOrderWinTheRound(OrderVariant variant) {
        try (GameHarness harness = GameHarness.launch(OrderGame.class, variant, FAST)) {
            harness.waitUntil(() -> targets(harness) == variant.targets(), TIMEOUT, "every target");
            assertThat(pictureLoaded(harness)).isTrue();
            for (int number = 1; number <= variant.targets(); number++) {
                int expected = number;
                harness.fixate(node -> isTarget(node, expected), FIXATION);
                harness.lookAway();
                assertThat(harness.goalsReached()).isEqualTo(number);
                assertThat(targets(harness)).isEqualTo(variant.targets() - number);
                assertThat(count(harness, OrderBoard.SUCCESS_STYLE)).isPositive();
            }
            // Looks away during the win transition (about 7 s), then a new round starts.
            harness.waitUntil(() -> targets(harness) == variant.targets(), TIMEOUT, "the next round");
            assertThat(count(harness, OrderBoard.SUCCESS_STYLE)).isZero();
            assertThat(harness.goalsReached()).isEqualTo(variant.targets());
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(2 * variant.targets());
            assertThat(harness.ended()).isFalse();
        }
    }

    @Test
    void aTargetOutOfOrderEndsTheRound() {
        try (GameHarness harness = GameHarness.launch(OrderGame.class, OrderVariant.TARGETS_5, FAST)) {
            harness.waitUntil(() -> targets(harness) == 5, TIMEOUT, "every target");
            harness.fixate(node -> isTarget(node, 1), FIXATION);
            harness.lookAway();
            harness.fixate(node -> isTarget(node, 3), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(count(harness, OrderBoard.FAIL_STYLE)).isEqualTo(1);
            assertThat(targets(harness)).isEqualTo(3);

            // The remaining targets no longer react.
            harness.fixate(node -> isTarget(node, 2), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(targets(harness)).isEqualTo(3);

            // One second later, a new round.
            harness.waitUntil(() -> count(harness, OrderBoard.FAIL_STYLE) == 0, TIMEOUT, "the failure mark to go");
            harness.waitUntil(() -> targets(harness) == 5, TIMEOUT, "the next round");
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(10);
            harness.fixate(node -> isTarget(node, 1), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(2);
        }
    }

    @Test
    void targetsIgnoreTheGazeUntilTheyHaveAllAppeared() {
        Settings slow = new Settings(Duration.ofMillis(400), 0.5, 0, 0, true, BackgroundStyle.DARK, 100,
            Locale.ENGLISH);
        try (GameHarness harness = GameHarness.launch(OrderGame.class, OrderVariant.TARGETS_3, slow)) {
            // At speed 0.5, a target every 2 s: the first one is alone for 2 s.
            assertThat(targets(harness)).isEqualTo(1);
            harness.fixate(node -> isTarget(node, 1), FIXATION);
            assertThat(gaugeShown(harness)).isFalse();
            harness.lookAway();
            assertThat(harness.goalsReached()).isZero();
            assertThat(targets(harness)).isEqualTo(1);
        }
    }

    @Test
    void aShortGlanceShowsTheGaugeOnly() {
        try (GameHarness harness = GameHarness.launch(OrderGame.class, OrderVariant.TARGETS_3, FAST)) {
            harness.waitUntil(() -> targets(harness) == 3, TIMEOUT, "every target");
            harness.fixate(node -> isTarget(node, 1), Duration.ofMillis(200));
            assertThat(gaugeShown(harness)).isTrue();
            harness.lookAway();
            assertThat(gaugeShown(harness)).isFalse();
            assertThat(harness.goalsReached()).isZero();
            assertThat(targets(harness)).isEqualTo(3);
        }
    }

    private static boolean isTarget(Node node, int number) {
        return (OrderBoard.TARGET_STYLE + "-" + number).equals(node.getId());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int targets(GameHarness harness) {
        return count(harness, OrderBoard.TARGET_STYLE);
    }

    private static int count(GameHarness harness, String style) {
        return FxToolkit.call(() -> count(harness.context().root(), style));
    }

    private static int count(Node node, String style) {
        int found = node.getStyleClass().contains(style) ? 1 : 0;
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found += count(child, style);
            }
        }
        return found;
    }

    private static boolean gaugeShown(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + OrderBoard.GAUGE_STYLE).stream()
            .anyMatch(gauge -> gauge.getOpacity() > 0 && ((ProgressIndicator) gauge).getProgress() > 0));
    }

    private static boolean pictureLoaded(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + OrderBoard.TARGET_STYLE) instanceof Parent
            target && target.getChildrenUnmodifiable().getFirst() instanceof javafx.scene.shape.Circle disc
            && disc.getFill() instanceof javafx.scene.paint.ImagePattern pattern && !pattern.getImage().isError());
    }
}
