package net.gazeplay.games.soundsoflife;

import javafx.scene.Node;
import javafx.scene.Parent;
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
 * Plays sounds of life for real with a simulated gaze, for every scene, then checks that nothing leaks. The
 * display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class SoundsOfLifeGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);

    @ParameterizedTest
    @EnumSource(SoundsOfLifeVariant.class)
    void lookingAtAnElementMakesItWiggleAndSound(SoundsOfLifeVariant variant) {
        try (GameHarness harness = GameHarness.launch(SoundsOfLifeGame.class, variant, FAST)) {
            assertThat(elements(harness)).isEqualTo(variant.scene().elements().size());
            assertThat(picturesLoaded(harness)).isTrue();
            // An element whose picture is not transparent at its centre (the gaze sees through transparent pixels).
            int element = opaqueElement(harness);

            harness.fixate(node -> isElement(node, element), Duration.ofMillis(200));
            assertThat(gaugeShown(harness)).isTrue();
            harness.lookAway();
            assertThat(gaugeShown(harness)).isFalse();
            assertThat(harness.goalsReached()).isZero();

            harness.fixate(node -> isElement(node, element), Duration.ofMillis(700));
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(gaugeShown(harness)).isFalse();
            harness.waitUntil(() -> rotation(harness, element) != 0, Duration.ofSeconds(5), "the element to wiggle");
            harness.lookAway();
            harness.fixate(node -> isElement(node, element), Duration.ofMillis(700));
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(2);
        }
    }

    private static boolean isElement(Node node, int index) {
        return (SoundsOfLifeGame.ELEMENT_STYLE + "-" + index).equals(node.getId());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int elements(GameHarness harness) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(SoundsOfLifeGame.ELEMENT_STYLE)).count());
    }

    private static boolean picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().getChildren().stream()
            .allMatch(node -> picture(node) == null || !picture(node).getImage().isError()));
    }

    private static ImageView picture(Node node) {
        if (node instanceof ImageView view) {
            return view;
        }
        return node instanceof Parent parent && parent.getChildrenUnmodifiable().getFirst() instanceof ImageView view
            ? view : null;
    }

    private static double rotation(GameHarness harness, int index) {
        return FxToolkit.call(() -> picture(harness.context().root()
            .lookup("#" + SoundsOfLifeGame.ELEMENT_STYLE + "-" + index)).getRotate());
    }

    private static int opaqueElement(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (int index = 0; ; index++) {
                ImageView view = picture(harness.context().root()
                    .lookup("#" + SoundsOfLifeGame.ELEMENT_STYLE + "-" + index));
                javafx.scene.image.Image image = view.getImage();
                int x = (int) (image.getWidth() / 2);
                int y = (int) (image.getHeight() / 2);
                if (image.getPixelReader().getColor(x, y).getOpacity() > 0.5) {
                    return index;
                }
            }
        });
    }

    private static boolean gaugeShown(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + SoundsOfLifeGame.GAUGE_STYLE).stream()
            .anyMatch(gauge -> gauge.getOpacity() > 0));
    }
}
