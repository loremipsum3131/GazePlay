package net.gazeplay.sdk.testkit;

import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rules of {@link net.gazeplay.sdk.GazeInteractions#modal}: ancestors of the layer never disabled, targets disabled
 * before the layer stay so, nested layers descending from the previous one, the game's own changes meanwhile.
 */
@Tag("fx")
class ModalLayerTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(300), 1, 0, 0, false,
        BackgroundStyle.DARK, 100, Locale.ENGLISH);

    /** Nodes and registrations of the running test, by name; cleared before the harness checks for leaks. */
    static final Map<String, Object> HELD = new HashMap<>();

    @GazePlayGame(id = "modal", category = GameCategory.ACTION_REACTION, variants = NoVariant.class)
    public static final class ModalGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            // Built by each test.
        }
    }

    private static Node node(String name) {
        return (Node) HELD.get(name);
    }

    /** Adds a target {@code name} (a dwell registration) to {@code parent}. */
    private static Rectangle target(GameContext context, Pane parent, String name, double x) {
        Rectangle rectangle = new Rectangle(x, 0, 50, 50);
        parent.getChildren().add(rectangle);
        context.gaze().onDwell(rectangle, () -> { });
        HELD.put(name, rectangle);
        return rectangle;
    }

    private static Pane layer(Pane parent, String name) {
        Pane layer = new Pane();
        parent.getChildren().add(layer);
        HELD.put(name, layer);
        return layer;
    }

    private static boolean disable(String name) {
        return FxToolkit.call(() -> node(name).isDisable());
    }

    private static void close(String registration) {
        FxToolkit.run(() -> ((GazeRegistration) HELD.get(registration)).close());
    }

    @Test
    void anAncestorOfTheLayerIsNeverDisabled() {
        try (GameHarness harness = GameHarness.launch(ModalGame.class, NoVariant.DEFAULT, SETTINGS)) {
            FxToolkit.run(() -> {
                GameContext context = harness.context();
                // A game following the gaze over its whole area (follow, cassebrique) and adding its layer there.
                context.gaze().onGaze(context.root(), (type, x, y) -> { });
                HELD.put("root", context.root());
                target(context, context.root(), "behind", 0);
                Pane layer = layer(context.root(), "layer");
                target(context, layer, "inside", 200);
                HELD.put("modal", context.gaze().modal(layer));
            });
            assertThat(disable("root")).isFalse();
            assertThat(disable("behind")).isTrue();
            // Disabling the area would disable the whole layer: the pointer could not close it.
            assertThat(FxToolkit.call(() -> node("inside").isDisabled())).isFalse();
            assertThat(FxToolkit.call(() -> node("layer").isDisabled())).isFalse();
            close("modal");
            assertThat(disable("behind")).isFalse();
            HELD.clear();
        }
    }

    @Test
    void aTargetDisabledBeforeTheLayerStaysDisabled() {
        try (GameHarness harness = GameHarness.launch(ModalGame.class, NoVariant.DEFAULT, SETTINGS)) {
            FxToolkit.run(() -> {
                GameContext context = harness.context();
                target(context, context.root(), "off", 0).setDisable(true);
                target(context, context.root(), "on", 100);
                HELD.put("modal", context.gaze().modal(layer(context.root(), "layer")));
            });
            assertThat(disable("off")).isTrue();
            assertThat(disable("on")).isTrue();
            close("modal");
            assertThat(disable("off")).isTrue();
            assertThat(disable("on")).isFalse();
            HELD.clear();
        }
    }

    @Test
    void nestedLayersDescendFromThePreviousOne() {
        try (GameHarness harness = GameHarness.launch(ModalGame.class, NoVariant.DEFAULT, SETTINGS)) {
            FxToolkit.run(() -> {
                GameContext context = harness.context();
                target(context, context.root(), "behind", 0);
                Pane outer = layer(context.root(), "outer");
                target(context, outer, "a", 100);
                HELD.put("outer-modal", context.gaze().modal(outer));
                Pane inner = layer(outer, "inner");
                target(context, inner, "b", 200);
                HELD.put("inner-modal", context.gaze().modal(inner));
            });
            assertThat(disable("behind")).isTrue();
            assertThat(disable("a")).isTrue();
            assertThat(disable("b")).isFalse();
            close("inner-modal");
            assertThat(disable("a")).isFalse();
            assertThat(disable("behind")).isTrue();
            close("outer-modal");
            assertThat(disable("behind")).isFalse();
            HELD.clear();
        }
    }

    @Test
    void theGameMustNotChangeTheDisableFlagOfItsTargetsWhileTheLayerIsOpen() {
        try (GameHarness harness = GameHarness.launch(ModalGame.class, NoVariant.DEFAULT, SETTINGS)) {
            FxToolkit.run(() -> {
                GameContext context = harness.context();
                target(context, context.root(), "behind", 0);
                HELD.put("modal", context.gaze().modal(layer(context.root(), "layer")));
                // The game disables a target the layer already disabled: not kept.
                node("behind").setDisable(true);
            });
            close("modal");
            assertThat(disable("behind")).isFalse();
            HELD.clear();
        }
    }
}
