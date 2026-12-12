package net.gazeplay.games.room;

import javafx.scene.Node;
import javafx.scene.SubScene;
import javafx.scene.transform.Rotate;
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
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Turns the camera with the simulated eye tracker and pointer, then checks that nothing leaks. Reads the camera
 * rotations only: the 3D rendering itself (not drawn by Xephyr) is to be checked on a real display.
 */
@Tag("fx")
class RoomGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);

    private static Predicate<Node> arrow(String direction) {
        return node -> node.getStyleClass().contains(RoomGame.ARROW_STYLE + "-" + direction);
    }

    @Test
    void eachPointerMoveOnAnArrowTurnsTheViewByAQuarterDegree() {
        try (GameHarness harness = GameHarness.launch(RoomGame.class, NoVariant.DEFAULT, SETTINGS)) {
            assertThat(angle(harness, 0)).isZero();
            assertThat(angle(harness, 1)).isZero();
            harness.pointer(arrow("east"), GazeEventType.ENTERED, 10, 10);
            harness.pointer(arrow("east"), GazeEventType.MOVED, 10, 10);
            harness.pointer(arrow("east"), GazeEventType.MOVED, 11, 10);
            assertThat(angle(harness, 0)).isCloseTo(0.5, within(1e-9));
            harness.pointer(arrow("north"), GazeEventType.MOVED, 10, 10);
            assertThat(angle(harness, 1)).isCloseTo(0.25, within(1e-9));
            harness.pointer(arrow("west"), GazeEventType.MOVED, 10, 10);
            assertThat(angle(harness, 0)).isCloseTo(0.25, within(1e-9));
            harness.pointer(arrow("south"), GazeEventType.MOVED, 10, 10);
            harness.pointer(arrow("south"), GazeEventType.MOVED, 10, 10);
            assertThat(angle(harness, 1)).isCloseTo(-0.25, within(1e-9));
        }
    }

    @Test
    void theEyeTrackerTurnsTheViewByATenthOfADegreePerSample() {
        try (GameHarness harness = GameHarness.launch(RoomGame.class, NoVariant.DEFAULT, SETTINGS)) {
            harness.fixate(arrow("west"), Duration.ofMillis(500));
            harness.lookAway();
            double yaw = angle(harness, 0);
            // A few tenths of a degree: one per sample, never the quarter of the pointer.
            assertThat(yaw).isNegative().isGreaterThan(-0.1 * 120);
            assertThat(Math.abs(yaw * 10 - Math.rint(yaw * 10))).isLessThan(1e-6);
            assertThat(angle(harness, 1)).isZero();

            harness.fixate(arrow("north"), Duration.ofMillis(400));
            harness.lookAway();
            assertThat(angle(harness, 1)).isPositive();
            assertThat(Math.abs(angle(harness, 1) * 10 - Math.rint(angle(harness, 1) * 10))).isLessThan(1e-6);
            assertThat(harness.goalsReached()).isZero();
        }
    }

    /** Angle of the camera's rotation {@code index}: 0 = around Y (v1 {@code rotateY}), 1 = around X. */
    private static double angle(GameHarness harness, int index) {
        SubScene view = (SubScene) harness.find(node -> node.getStyleClass().contains(RoomGame.VIEW_STYLE));
        return FxToolkit.call(() -> ((Rotate) view.getCamera().getTransforms().get(index)).getAngle());
    }
}
