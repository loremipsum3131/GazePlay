package net.gazeplay.games.ladder;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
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
 * Plays Ladder for real with a simulated gaze, then checks that nothing leaks. The display's pointer (a gaze
 * channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class LadderGameSmokeTest {

    /** Fixation 400 ms; animation speed 0.1: a segment lasts 50 ms (v1: ratio / 2 seconds). */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 0.1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    /** v1 button: 300 ms, then the fixation. */
    private static final Duration FIXATION = Duration.ofMillis(900);

    @Test
    void choosingALadderWalksItDownToThePictures() {
        try (GameHarness harness = GameHarness.launch(LadderGame.class, NoVariant.DEFAULT, FAST)) {
            assertThat(count(harness, LadderGame.BUTTON_STYLE, node -> !node.isDisable())).isEqualTo(5);
            assertThat(count(harness, LadderGame.SEGMENT_STYLE, node -> true)).isEqualTo(62);
            assertThat(count(harness, LadderGame.PICTURE_STYLE, LadderGameSmokeTest::hasPicture)).isEqualTo(5);
            assertThat(count(harness, LadderGame.PLAYER_STYLE, node -> true)).isZero();

            harness.fixate(node -> isButton(node, 2), FIXATION);
            harness.lookAway();
            assertThat(count(harness, LadderGame.PLAYER_STYLE, LadderGameSmokeTest::hasPicture)).isEqualTo(1);
            assertThat(count(harness, LadderGame.BUTTON_STYLE, node -> !node.isDisable())).isZero();
            assertThat(count(harness, LadderGame.BUTTON_STYLE, node -> node.getOpacity() > 0)).isEqualTo(1);
            assertThat(count(harness, LadderGame.BUTTON_STYLE, node -> isButton(node, 2) && node.getOpacity() == 1))
                .isEqualTo(1);

            // The player ends at the bottom of an upright, then the win transition and the end of the round.
            harness.waitUntil(() -> playerAtTheBottom(harness), Duration.ofSeconds(10), "the bottom");
            assertThat(count(harness, LadderGame.SEGMENT_STYLE, node -> Color.RED.equals(((Line) node).getStroke())))
                .isGreaterThanOrEqualTo(10);
            harness.waitUntil(harness::ended, Duration.ofSeconds(15), "the end of the round");
        }
    }

    @Test
    void theButtonWaitsTheV1StartDelay() {
        try (GameHarness harness = GameHarness.launch(LadderGame.class, NoVariant.DEFAULT, FAST)) {
            // 300 ms + 400 ms are needed: 550 ms only show the gauge.
            harness.fixate(node -> isButton(node, 0), Duration.ofMillis(550));
            assertThat(count(harness, LadderGame.PLAYER_STYLE, node -> true)).isZero();
            harness.lookAway();
            harness.fixate(node -> isButton(node, 0), Duration.ofMillis(550));
            harness.lookAway();
            assertThat(count(harness, LadderGame.PLAYER_STYLE, node -> true)).isZero();
            assertThat(count(harness, LadderGame.BUTTON_STYLE, node -> !node.isDisable())).isEqualTo(5);
        }
    }

    private static boolean isButton(Node node, int column) {
        return (LadderGame.BUTTON_STYLE + "-" + column).equals(node.getId());
    }

    private static boolean hasPicture(Node node) {
        return node instanceof Rectangle rectangle && rectangle.getFill() instanceof ImagePattern pattern
            && !pattern.getImage().isError();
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

    private static boolean playerAtTheBottom(GameHarness harness) {
        return FxToolkit.call(() -> {
            Node player = harness.context().root().lookup("." + LadderGame.PLAYER_STYLE);
            double height = harness.context().heightProperty().get();
            // Bottom of the uprights: 80 % of the height; the player is centred on it.
            return player != null && Math.abs(player.getTranslateY() + height / 20 - 0.8 * height) < 0.5;
        });
    }
}
