package net.gazeplay.games.race;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.robot.Robot;
import javafx.stage.Window;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The real pointer (mouse mode, software driving the cursor from the eyes) on the frogs race. Tagged pointer: run by
 * fxPointerTest on a nested or virtual display, never on a developer's desktop.
 */
@Tag("fx")
@Tag("pointer")
class RaceGamePointerTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final String PROBE = "race-pointer-test-probe";

    /**
     * A still pointer catches a fly; the fly fades out under it and reappears elsewhere, reusing the same node. The
     * reappeared fly must not be caught by the pointer it never touched (JavaFX still reports the node as hovered
     * during the pulse it moves in).
     */
    @Test
    void aFlyCaughtUnderAStillPointerIsNotCaughtAgainWhereItReappears() {
        try (GameHarness harness = GameHarness.launch(RaceGame.class, NoVariant.DEFAULT, FAST)) {
            try {
                double[] caughtAt = catchOneWithThePointer(harness);
                // The caught fly fades out in 500 ms under the still pointer, then reappears elsewhere.
                harness.waitUntil(() -> probe(harness, fly -> fly.getLayoutX() != caughtAt[0]
                    || fly.getLayoutY() != caughtAt[1]), Duration.ofSeconds(3), "the caught fly to reappear");
                // Several frames later, the reappeared fly is still flying: not caught.
                harness.waitFor(Duration.ofMillis(300));
                assertThat(probe(harness, fly -> fly.getOpacity() == 1 && flash(fly) == 0))
                    .as("the reappeared fly is not caught by the pointer resting where it was caught").isTrue();
            } finally {
                parkPointer(harness);
            }
        }
    }

    /** Puts the pointer on a fly until one is caught by it, marks the caught fly and returns its position. */
    private static double[] catchOneWithThePointer(GameHarness harness) {
        for (int attempt = 0; attempt < 10; attempt++) {
            FxToolkit.run(() -> {
                Node fly = flies(harness).filter(node -> node.getOpacity() == 1 && node.getScaleX() < 1.2)
                    .findFirst().orElseThrow();
                var bounds = fly.localToScreen(fly.getBoundsInLocal());
                new Robot().mouseMove(bounds.getCenterX(), bounds.getCenterY());
            });
            try {
                harness.waitUntil(() -> FxToolkit.call(() -> flies(harness).anyMatch(fly -> flash(fly) == 1)),
                    Duration.ofSeconds(1), "a fly to be caught by the pointer");
            } catch (AssertionError missed) {
                continue; // the fly flew away before the pointer arrived
            }
            return FxToolkit.call(() -> {
                Node caught = flies(harness).filter(fly -> flash(fly) == 1).findFirst().orElseThrow();
                caught.getProperties().put(PROBE, true);
                return new double[] {caught.getLayoutX(), caught.getLayoutY()};
            });
        }
        throw new AssertionError("The pointer never caught a fly");
    }

    private static java.util.stream.Stream<Node> flies(GameHarness harness) {
        return harness.context().root().lookupAll("." + RaceGame.FLY_STYLE).stream();
    }

    /** Opacity of the flash shown on a caught fly (its first picture). */
    private static double flash(Node fly) {
        return ((Parent) fly).getChildrenUnmodifiable().getFirst().getOpacity();
    }

    private static boolean probe(GameHarness harness, java.util.function.Predicate<Node> test) {
        return FxToolkit.call(() -> {
            Optional<Node> fly = flies(harness).filter(node -> node.getProperties().containsKey(PROBE)).findFirst();
            return fly.isPresent() && test.test(fly.get());
        });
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
