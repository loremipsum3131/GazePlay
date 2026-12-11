package net.gazeplay.games.colorblend;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Shape;
import net.gazeplay.games.colorblend.logic.PaletteColor;
import net.gazeplay.games.colorblend.logic.Rgb;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays color blend with a simulated eye tracker, then checks that nothing leaks. The display's pointer (a gaze
 * channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class ColorBlendGameSmokeTest {

    /** Fixation of 400 ms, gauge in the user's colour (blue). */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH, true, "BLUE", 100);
    private static final Duration FIXATION = Duration.ofSeconds(1);
    /** Shorter than the fixation length. */
    private static final Duration TOO_SHORT = Duration.ofMillis(200);
    /** Longer than the fixation length, shorter than the 300 ms delay of a v1 button plus the fixation length. */
    private static final Duration WITHOUT_BUTTON_DELAY = Duration.ofMillis(620);

    @Test
    void coloursAreBlendedInTheCircleAndTheGlassEmptiesIt() {
        try (GameHarness harness = GameHarness.launch(ColorBlendGame.class, NoVariant.DEFAULT, FAST)) {
            assertThat(picturesLoaded(harness)).isTrue();
            assertThat(circleFill(harness)).isNull();

            choose(harness, PaletteColor.RED);
            assertThat(circleFill(harness)).isEqualTo(Color.RED);
            // The first colour keeps its outline.
            assertThat(stroke(harness, PaletteColor.RED)).isEqualTo(Color.RED.darker());

            choose(harness, PaletteColor.YELLOW);
            assertThat(circleFill(harness)).isEqualTo(ColorBlendBoard.fx(new Rgb(1, 0.5, 0)));
            // A colour blended in is outlined in white (v1).
            assertThat(stroke(harness, PaletteColor.YELLOW)).isEqualTo(Color.WHITE);

            harness.fixate(ColorBlendGameSmokeTest::isGlass, FIXATION);
            harness.lookAway();
            assertThat(circleFill(harness)).isNull();
            // The outlines stay after the glass, as in v1.
            assertThat(stroke(harness, PaletteColor.YELLOW)).isEqualTo(Color.WHITE);

            choose(harness, PaletteColor.DARKBLUE);
            assertThat(circleFill(harness)).isEqualTo(Color.DARKBLUE);
            assertThat(stroke(harness, PaletteColor.DARKBLUE)).isEqualTo(Color.DARKBLUE.darker());
            assertThat(harness.goalsReached()).isZero();
            assertThat(harness.ended()).isFalse();
        }
    }

    @Test
    void aColourIsChosenAfterTheFixationLengthWithoutButtonDelayOncePerVisit() {
        try (GameHarness harness = GameHarness.launch(ColorBlendGame.class, NoVariant.DEFAULT, FAST)) {
            harness.fixate(node -> isColor(node, PaletteColor.GREEN), TOO_SHORT);
            harness.lookAway();
            assertThat(circleFill(harness)).isNull();

            // v1 GazeIndicator-like timeline: no start delay.
            harness.fixate(node -> isColor(node, PaletteColor.GREEN), WITHOUT_BUTTON_DELAY);
            assertThat(circleFill(harness)).isEqualTo(Color.GREEN);
            harness.lookAway();

            // Staying on a colour chooses it once: a second choice would outline it in white.
            harness.fixate(node -> isColor(node, PaletteColor.PINK), Duration.ofMillis(1500));
            harness.lookAway();
            assertThat(stroke(harness, PaletteColor.PINK)).isEqualTo(Color.WHITE);
            Paint once = circleFill(harness);
            assertThat(once).isEqualTo(ColorBlendBoard.fx(PaletteColor.GREEN.rgb().blend(PaletteColor.PINK.rgb())));

            harness.fixate(node -> isColor(node, PaletteColor.PINK), Duration.ofMillis(1500));
            harness.lookAway();
            assertThat(circleFill(harness)).isEqualTo(ColorBlendBoard.fx(
                PaletteColor.GREEN.rgb().blend(PaletteColor.PINK.rgb()).blend(PaletteColor.PINK.rgb())));
        }
    }

    @Test
    void theGaugeShowsOverTheLookedAtTargetInTheUserColourUntilTheGazeLeaves() {
        try (GameHarness harness = GameHarness.launch(ColorBlendGame.class, NoVariant.DEFAULT, FAST)) {
            assertThat(gaugeOpacity(harness)).isZero();

            harness.fixate(node -> isColor(node, PaletteColor.MAGENTA), FIXATION);
            // Still looked at: the gauge stays full over the colour.
            assertThat(gaugeOpacity(harness)).isEqualTo(1);
            assertThat(gaugeProgress(harness)).isEqualTo(1);
            assertThat(gaugeStyle(harness)).isEqualTo(FAST.progressBarStyle());
            assertThat(gaugeOverlaps(harness, "#" + ColorBlendBoard.colorId(PaletteColor.MAGENTA))).isTrue();

            harness.lookAway();
            assertThat(gaugeOpacity(harness)).isZero();
            assertThat(gaugeProgress(harness)).isZero();

            harness.fixate(ColorBlendGameSmokeTest::isGlass, TOO_SHORT);
            assertThat(gaugeOpacity(harness)).isEqualTo(1);
            assertThat(gaugeOverlaps(harness, "#" + ColorBlendBoard.GLASS_ID)).isTrue();
            harness.lookAway();
            assertThat(gaugeOpacity(harness)).isZero();
        }
    }

    private static void choose(GameHarness harness, PaletteColor color) {
        harness.fixate(node -> isColor(node, color), FIXATION);
        harness.lookAway();
    }

    private static boolean isColor(Node node, PaletteColor color) {
        return ColorBlendBoard.colorId(color).equals(node.getId());
    }

    private static boolean isGlass(Node node) {
        return ColorBlendBoard.GLASS_ID.equals(node.getId());
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static Pane root(GameHarness harness) {
        return harness.context().root();
    }

    private static Paint circleFill(GameHarness harness) {
        return FxToolkit.call(() -> ((Circle) root(harness).lookup("#" + ColorBlendBoard.CIRCLE_ID)).getFill());
    }

    private static Paint stroke(GameHarness harness, PaletteColor color) {
        return FxToolkit.call(() -> ((Shape) root(harness).lookup("#" + ColorBlendBoard.colorId(color))).getStroke());
    }

    private static double gaugeOpacity(GameHarness harness) {
        return FxToolkit.call(() -> root(harness).lookup("#" + ColorBlendBoard.GAUGE_ID).getOpacity());
    }

    private static double gaugeProgress(GameHarness harness) {
        return FxToolkit.call(() ->
            ((ProgressIndicator) root(harness).lookup("#" + ColorBlendBoard.GAUGE_ID)).getProgress());
    }

    private static String gaugeStyle(GameHarness harness) {
        return FxToolkit.call(() -> root(harness).lookup("#" + ColorBlendBoard.GAUGE_ID).getStyle());
    }

    private static boolean gaugeOverlaps(GameHarness harness, String target) {
        return FxToolkit.call(() -> {
            Node gauge = root(harness).lookup("#" + ColorBlendBoard.GAUGE_ID);
            Bounds gaugeBounds = gauge.localToScene(gauge.getBoundsInLocal());
            Node node = root(harness).lookup(target);
            Bounds targetBounds = node.localToScene(node.getBoundsInLocal());
            return gaugeBounds.getWidth() > 0 && targetBounds.contains(gaugeBounds.getCenterX(),
                gaugeBounds.getCenterY());
        });
    }

    private static boolean picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> {
            Pane area = (Pane) root(harness).getChildren().getFirst();
            boolean background = area.getBackground() != null && !area.getBackground().getImages().isEmpty()
                && !area.getBackground().getImages().getFirst().getImage().isError();
            ImageView glass = (ImageView) root(harness).lookup("ImageView");
            return background && glass != null && glass.getImage() != null && !glass.getImage().isError();
        });
    }
}
