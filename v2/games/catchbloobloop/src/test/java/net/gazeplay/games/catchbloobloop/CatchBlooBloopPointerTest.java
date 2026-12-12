package net.gazeplay.games.catchbloobloop;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.robot.Robot;
import javafx.stage.Window;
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
 * The real pointer (mouse mode, software driving the cursor from the eyes) resting where BlooBloop first appears:
 * JavaFX reports its hover late, after the appearance; it must never catch him by itself. Tagged pointer: run by
 * fxPointerTest on a nested or virtual display, never on a developer's desktop.
 */
@Tag("fx")
@Tag("pointer")
class CatchBlooBloopPointerTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);

    private static boolean isTarget(Node node) {
        return node.getStyleClass().contains(BlooBloopHunt.TARGET_STYLE);
    }

    /** Centre of the gaze target on the screen. */
    private static double[] centre(GameHarness harness) {
        Node target = harness.find(CatchBlooBloopPointerTest::isTarget);
        return FxToolkit.call(() -> {
            Bounds bounds = target.localToScreen(target.getBoundsInLocal());
            return new double[] {bounds.getCenterX(), bounds.getCenterY(), bounds.getWidth()};
        });
    }

    @Test
    void aStillPointerWhereHeFirstAppearsNeverCatchesHimButAMovingOneDoes() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.LARGE, FAST)) {
            try {
                // Placed (hidden) 400 ms before his first appearance: the pointer goes there and stays still.
                double[] at = centre(harness);
                FxToolkit.run(() -> new Robot().mouseMove(at[0], at[1]));
                harness.waitFor(Duration.ofMillis(2500));
                assertThat(harness.goalsReached()).as("no catch by a pointer that never moved").isZero();

                // A real move: off him, then back on him.
                FxToolkit.run(() -> new Robot().mouseMove(at[0] + at[2], at[1]));
                harness.waitFor(Duration.ofMillis(150));
                for (int i = 0; i < 20 && harness.goalsReached() == 0; i++) {
                    double dx = i % 2 == 0 ? 0 : 6;
                    FxToolkit.run(() -> new Robot().mouseMove(at[0] + dx, at[1]));
                    harness.waitFor(Duration.ofMillis(60));
                }
                harness.waitUntil(() -> harness.goalsReached() == 1, Duration.ofSeconds(2), "the catch by the pointer");
            } finally {
                parkPointer(harness);
            }
        }
    }

    /** Moves the pointer off the window, so that it holds no game node when the harness checks for leaks. */
    private static void parkPointer(GameHarness harness) {
        FxToolkit.run(() -> {
            Window window = harness.context().root().getScene().getWindow();
            new Robot().mouseMove(window.getX() + window.getWidth() + 50, window.getY() + window.getHeight() + 50);
        });
        harness.waitFor(Duration.ofMillis(150));
    }
}
