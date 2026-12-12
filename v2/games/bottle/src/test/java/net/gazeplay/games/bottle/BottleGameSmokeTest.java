package net.gazeplay.games.bottle;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.ImageView;
import javafx.scene.text.Text;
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
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays Bottle for real with a simulated gaze, for every variant, then checks that nothing leaks. The display's
 * pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class BottleGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    /** v1 button: 300 ms, then the fixation. */
    private static final Duration FIXATION = Duration.ofMillis(900);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @ParameterizedTest
    @EnumSource(BottleVariant.class)
    void lookingAtABottleBreaksIt(BottleVariant variant) {
        try (GameHarness harness = GameHarness.launch(BottleGame.class, variant, FAST)) {
            assertThat(count(harness, node -> !node.isDisable())).isEqualTo(variant.count());
            assertThat(picturesLoaded(harness)).isTrue();
            assertThat(score(harness)).isEqualTo("0");

            harness.fixate(node -> isBottle(node, 0), FIXATION);
            harness.lookAway();
            harness.waitUntil(() -> "1".equals(score(harness)), TIMEOUT, "the ball to land");
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(count(harness, node -> !node.isDisable())).isEqualTo(variant.count() - 1);
            harness.waitUntil(() -> opacity(harness, 0) == 0, TIMEOUT, "the broken bottle to fade out");
        }
    }

    @Test
    void aShortGlanceDoesNothing() {
        try (GameHarness harness = GameHarness.launch(BottleGame.class, BottleVariant.NORMAL_4, FAST)) {
            // 300 ms + 400 ms are needed.
            harness.fixate(node -> isBottle(node, 1), Duration.ofMillis(550));
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(700));
            assertThat(ballVisible(harness)).isFalse();
            assertThat(harness.goalsReached()).isZero();
            assertThat(count(harness, node -> !node.isDisable())).isEqualTo(4);
        }
    }

    @Test
    void breakingEveryBottleEndsTheGame() {
        try (GameHarness harness = GameHarness.launch(BottleGame.class, BottleVariant.BIG_4, FAST)) {
            for (int index = 0; index < 4; index++) {
                int bottle = index;
                harness.fixate(node -> isBottle(node, bottle), FIXATION);
                harness.lookAway();
                harness.waitUntil(() -> harness.goalsReached() == bottle + 1, TIMEOUT, "the ball to land");
            }
            assertThat(score(harness)).isEqualTo("4");
            assertThat(count(harness, node -> !node.isDisable())).isZero();
            harness.waitUntil(harness::ended, TIMEOUT, "the end of the round");
        }
    }

    @Test
    void endlessBottlesComeBack() {
        try (GameHarness harness = GameHarness.launch(BottleGame.class, BottleVariant.INFINITY_4, FAST)) {
            harness.fixate(node -> isBottle(node, 3), FIXATION);
            harness.lookAway();
            harness.waitUntil(() -> harness.goalsReached() == 1, TIMEOUT, "the ball to land");
            harness.waitUntil(() -> opacity(harness, 3) == 0, TIMEOUT, "the broken bottle to fade out");
            harness.waitUntil(() -> opacity(harness, 3) == 1 && count(harness, node -> !node.isDisable()) == 4,
                TIMEOUT, "the bottle to come back");
            assertThat(bottleWhole(harness, 3)).isTrue();
            harness.fixate(node -> isBottle(node, 3), FIXATION);
            harness.lookAway();
            harness.waitUntil(() -> harness.goalsReached() == 2, TIMEOUT, "the second ball to land");
            assertThat(score(harness)).isEqualTo("2");
            assertThat(harness.ended()).isFalse();
        }
    }

    private static boolean isBottle(Node node, int index) {
        return (BottleGame.BOTTLE_STYLE + "-" + index).equals(node.getId());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int count(GameHarness harness, Predicate<Node> filter) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(BottleGame.BOTTLE_STYLE) && filter.test(node)).count());
    }

    private static double opacity(GameHarness harness, int index) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + BottleGame.BOTTLE_STYLE + "-" + index)
            .getOpacity());
    }

    private static String score(GameHarness harness) {
        return FxToolkit.call(() -> ((Text) harness.context().root().lookup("." + BottleGame.SCORE_STYLE)).getText());
    }

    private static boolean ballVisible(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + BottleGame.BALL_STYLE).isVisible());
    }

    private static boolean picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(BottleGame.BOTTLE_STYLE))
            .allMatch(node -> picture(node) != null && !picture(node).getImage().isError()));
    }

    private static boolean bottleWhole(GameHarness harness, int index) {
        return FxToolkit.call(() -> {
            Node bottle = harness.context().root().lookup("#" + BottleGame.BOTTLE_STYLE + "-" + index);
            Node other = harness.context().root().lookup("#" + BottleGame.BOTTLE_STYLE + "-" + (index + 3) % 4);
            return picture(bottle).getImage().equals(picture(other).getImage());
        });
    }

    private static ImageView picture(Node bottle) {
        for (Node child : ((Parent) bottle).getChildrenUnmodifiable()) {
            if (child instanceof ImageView view) {
                return view;
            }
        }
        return null;
    }
}
