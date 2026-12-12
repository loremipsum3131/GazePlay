package net.gazeplay.games.dottodot;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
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
 * Plays dot to dot for real with a simulated gaze, for every variant, then checks that nothing leaks. The display's
 * pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class DotToDotGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @ParameterizedTest
    @EnumSource(DotToDotVariant.class)
    void joiningTheDotsInOrderCompletesTheFigure(DotToDotVariant variant) {
        try (GameHarness harness = GameHarness.launch(DotToDotGame.class, variant, FAST)) {
            int dots = count(harness, DotToDotGame.DOT_STYLE);
            assertThat(dots).isBetween(3, 11);
            if (variant.dynamic()) {
                assertThat(dots).isEqualTo(3);
            }
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(2);

            look(harness, 1);
            assertThat(red(harness, 1)).isTrue();
            assertThat(count(harness, DotToDotGame.LINE_STYLE)).isZero();
            // Out of order: nothing changes.
            look(harness, 3);
            assertThat(red(harness, 3)).isFalse();
            for (int number = 2; number <= dots; number++) {
                look(harness, number);
                assertThat(red(harness, number)).isTrue();
                assertThat(count(harness, DotToDotGame.LINE_STYLE)).isEqualTo(number - 1);
            }
            assertThat(harness.goalsReached()).isZero();
            look(harness, 1);
            assertThat(count(harness, DotToDotGame.LINE_STYLE)).isEqualTo(dots);
            assertThat(harness.goalsReached()).isEqualTo(1);

            // Looks away during the win transition, then another figure.
            harness.waitUntil(() -> count(harness, DotToDotGame.LINE_STYLE) == 0, TIMEOUT, "the next figure");
            assertThat(red(harness, 1)).isFalse();
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(4);
        }
    }

    @Test
    void aShortGlanceShowsTheGaugeOnly() {
        try (GameHarness harness = GameHarness.launch(DotToDotGame.class, DotToDotVariant.NUMBERS, FAST)) {
            harness.fixate(node -> isDot(node, 1), Duration.ofMillis(200));
            assertThat(gaugeShown(harness)).isTrue();
            harness.lookAway();
            assertThat(gaugeShown(harness)).isFalse();
            assertThat(red(harness, 1)).isFalse();
        }
    }

    private static void look(GameHarness harness, int number) {
        harness.fixate(node -> isDot(node, number), FIXATION);
        harness.lookAway();
    }

    private static boolean isDot(Node node, int number) {
        return (DotToDotGame.DOT_STYLE + "-" + number).equals(node.getId());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int count(GameHarness harness, String style) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(style)).count());
    }

    private static boolean red(GameHarness harness, int number) {
        return FxToolkit.call(() -> {
            Parent dot = (Parent) harness.context().root().lookup("#" + DotToDotGame.DOT_STYLE + "-" + number);
            StackPane shape = (StackPane) dot.getChildrenUnmodifiable().getFirst();
            return shape.getChildren().stream().allMatch(circle -> Color.RED.equals(((Circle) circle).getFill()));
        });
    }

    private static boolean gaugeShown(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + DotToDotGame.GAUGE_STYLE).stream()
            .anyMatch(gauge -> gauge.getOpacity() > 0));
    }
}
