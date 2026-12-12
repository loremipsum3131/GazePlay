package net.gazeplay.games.cakes;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.ImageView;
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
 * Plays the cake factory for real with a simulated gaze (the eye tracker channel), for every variant, then checks
 * that nothing leaks. The display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class CakesGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    /** v1 button: 300 ms, then the fixation. */
    private static final Duration FIXATION = Duration.ofMillis(900);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Test
    void aCakeLikeTheModelWins() {
        try (GameHarness harness = GameHarness.launch(CakesGame.class, CakeVariant.ONELAYER, FAST)) {
            harness.waitUntil(() -> count(harness, CakesGame.CAKE_STYLE) == 1, TIMEOUT, "the grab to bring the cake");
            assertThat(activeButtons(harness)).isEqualTo(3);
            // The sweets need an icing first (v1: half transparent and disabled).
            assertThat(isActive(harness, "menu2")).isFalse();
            for (int layer = 0; layer < 4; layer++) {
                int value = modelValue(harness, layer);
                press(harness, "menu" + layer);
                assertThat(isActive(harness, layer + "" + value)).isTrue();
                press(harness, layer + "" + value);
                if (layer < 3) {
                    press(harness, "return");
                    // The sweets are offered once an icing is chosen.
                    assertThat(isActive(harness, "menu2")).isEqualTo(layer >= 1);
                }
            }
            assertThat(activeButtons(harness)).isZero();
            harness.waitUntil(() -> harness.goalsReached() == 3, TIMEOUT, "the win transition and the count");
            harness.waitUntil(() -> activeButtons(harness) == 3, TIMEOUT, "a new cake");
        }
    }

    @Test
    void aFinishedFloorBringsTheNextOne() {
        try (GameHarness harness = GameHarness.launch(CakesGame.class, CakeVariant.THREELAYERS, FAST)) {
            harness.waitUntil(() -> count(harness, CakesGame.CAKE_STYLE) == 1, TIMEOUT, "the grab to bring the cake");
            for (int layer = 0; layer < 3; layer++) {
                int value = modelValue(harness, layer);
                press(harness, "menu" + layer);
                press(harness, layer + "" + value);
                if (layer < 2) {
                    press(harness, "return");
                }
            }
            // The floor is like the model: back to the menu, and the grab brings the second floor.
            harness.waitUntil(() -> count(harness, CakesGame.CAKE_STYLE) == 2, TIMEOUT, "the second floor");
            assertThat(isActive(harness, "menu0")).isTrue();
            assertThat(isActive(harness, "menu2")).isFalse();
            assertThat(harness.goalsReached()).isZero();
        }
    }

    @Test
    void theHiddenModelShowsAgainUnderTheGaze() {
        try (GameHarness harness = GameHarness.launch(CakesGame.class, CakeVariant.THREELAYERSHIDEN, FAST)) {
            harness.fixate(node -> node.getStyleClass().contains(CakesGame.MODEL_STYLE), Duration.ofMillis(200));
            harness.lookAway();
            // v1: 500 ms after the gaze leaves, the model fades out in 500 ms.
            harness.waitUntil(() -> modelOpacity(harness) == 0, TIMEOUT, "the model to fade out");
            harness.fixate(node -> node.getStyleClass().contains(CakesGame.MODEL_STYLE), Duration.ofMillis(200));
            assertThat(modelOpacity(harness)).isEqualTo(1);
            harness.lookAway();
        }
    }

    private static void press(GameHarness harness, String button) {
        harness.fixate(node -> (CakesGame.BUTTON_STYLE + "-" + button).equals(node.getId()) && !node.isDisable(),
            FIXATION);
        harness.lookAway();
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int count(GameHarness harness, String style) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(style)).count());
    }

    private static int activeButtons(GameHarness harness) {
        return FxToolkit.call(() -> (int) harness.context().root().lookupAll("." + CakesGame.BUTTON_STYLE).stream()
            .filter(node -> !node.isDisable() && node.getOpacity() == 1).count());
    }

    private static boolean isActive(GameHarness harness, String button) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + CakesGame.BUTTON_STYLE).stream()
            .anyMatch(node -> (CakesGame.BUTTON_STYLE + "-" + button).equals(node.getId()) && !node.isDisable()
                && node.getOpacity() == 1));
    }

    /** Value of {@code layer} of the first floor of the model, read from its pictures ({@code <layer><value>.png}). */
    private static int modelValue(GameHarness harness, int layer) {
        return FxToolkit.call(() -> {
            Parent model = (Parent) harness.context().root().lookup("." + CakesGame.MODEL_STYLE);
            Node view = model.getChildrenUnmodifiable().get(layer);
            String url = ((ImageView) view).getImage().getUrl();
            String name = url.substring(url.lastIndexOf('/') + 1, url.lastIndexOf('.'));
            assertThat(name).startsWith(Integer.toString(layer));
            return Integer.parseInt(name.substring(1));
        });
    }

    private static double modelOpacity(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + CakesGame.MODEL_STYLE).getOpacity());
    }
}
