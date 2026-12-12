package net.gazeplay.games.draw;

import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import net.gazeplay.gaze.GazeEventType;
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
 * Draws with the simulated pointer and eye tracker on the drawing area (1280 x 800 window: area of 853 x 533), then
 * checks that nothing leaks.
 */
@Tag("fx")
class DrawGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);

    private static boolean isCanvas(Node node) {
        return node.getStyleClass().contains(DrawGame.CANVAS_STYLE);
    }

    @Test
    void thePointerDrawsALineInTheNextColourOfTheRainbowAtEachEntry() {
        try (GameHarness harness = GameHarness.launch(DrawGame.class, NoVariant.DEFAULT, SETTINGS)) {
            assertThat(size(harness, true)).isCloseTo(1280 / 1.5, org.assertj.core.data.Offset.offset(0.01));
            assertThat(size(harness, false)).isCloseTo(800 / 1.5, org.assertj.core.data.Offset.offset(0.01));
            assertThat(pixel(harness, 200, 100)).isEqualTo(Color.TRANSPARENT);

            harness.pointer(DrawGameSmokeTest::isCanvas, GazeEventType.ENTERED, 100, 100);
            harness.pointer(DrawGameSmokeTest::isCanvas, GazeEventType.MOVED, 100, 100);
            harness.pointer(DrawGameSmokeTest::isCanvas, GazeEventType.MOVED, 300, 100);
            harness.pointer(DrawGameSmokeTest::isCanvas, GazeEventType.EXITED, 300, 100);
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(pixel(harness, 200, 100)).isEqualTo(Color.web("#4B0082"));

            harness.pointer(DrawGameSmokeTest::isCanvas, GazeEventType.ENTERED, 100, 300);
            harness.pointer(DrawGameSmokeTest::isCanvas, GazeEventType.MOVED, 100, 300);
            harness.pointer(DrawGameSmokeTest::isCanvas, GazeEventType.MOVED, 300, 300);
            assertThat(harness.goalsReached()).isEqualTo(2);
            assertThat(pixel(harness, 200, 300)).isEqualTo(Color.web("#0000FF"));
        }
    }

    @Test
    void theEyeTrackerDrawsWhereTheGazeGoes() {
        try (GameHarness harness = GameHarness.launch(DrawGame.class, NoVariant.DEFAULT, SETTINGS)) {
            harness.fixatePoint(DrawGameSmokeTest::isCanvas, 100, 200, Duration.ofMillis(400));
            harness.fixatePoint(DrawGameSmokeTest::isCanvas, 500, 200, Duration.ofMillis(400));
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(pixel(harness, 300, 200)).isEqualTo(Color.web("#4B0082"));
            assertThat(pixel(harness, 300, 400)).isEqualTo(Color.TRANSPARENT);
        }
    }

    private static double size(GameHarness harness, boolean width) {
        Canvas canvas = (Canvas) harness.find(DrawGameSmokeTest::isCanvas);
        return FxToolkit.call(() -> width ? canvas.getWidth() : canvas.getHeight());
    }

    /** Colour of the drawing at ({@code x}, {@code y}) of the canvas. */
    private static Color pixel(GameHarness harness, int x, int y) {
        Canvas canvas = (Canvas) harness.find(DrawGameSmokeTest::isCanvas);
        return FxToolkit.call(() -> {
            SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(Color.TRANSPARENT);
            WritableImage image = canvas.snapshot(parameters, null);
            return image.getPixelReader().getColor(x, y);
        });
    }
}
