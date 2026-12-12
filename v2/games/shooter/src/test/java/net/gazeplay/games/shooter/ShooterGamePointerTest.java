package net.gazeplay.games.shooter;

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
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The real pointer (mouse mode, software driving the cursor from the eyes) on Shoot the Biboules. Tagged pointer: run
 * by fxPointerTest on a nested or virtual display, never on a developer's desktop.
 */
@Tag("fx")
@Tag("pointer")
class ShooterGamePointerTest {

    private static final Settings NORMAL = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final String PROBE = "shooter-pointer-test-probe";
    /** Targets this far from the cage exit only: a pointer resting at the exit shoots each new target (v1). */
    private static final double AWAY_FROM_CAGE = 150;

    /**
     * A still pointer shoots a target; the target fades out under it and a new one leaves the cage, reusing the same
     * node. The new target must not be shot by the pointer it never touched (JavaFX still reports the node as hovered
     * during the pulse it moves in).
     */
    @Test
    void aTargetShotUnderAStillPointerDoesNotShootTheNextOne() {
        try (GameHarness harness = GameHarness.launch(ShooterGame.class, NoVariant.DEFAULT, NORMAL)) {
            try {
                harness.waitUntil(() -> FxToolkit.call(() -> targets(harness).count() == ShooterBoard.TARGETS),
                    Duration.ofSeconds(5), "the five targets");
                double[] shotAt = shootOneWithThePointer(harness);
                // The shot target fades out in 500 ms under the still pointer, then leaves the cage again.
                harness.waitUntil(() -> probe(harness, target -> target.getTranslateX() != shotAt[0]
                    || target.getTranslateY() != shotAt[1]), Duration.ofSeconds(3), "the next target");
                // Several frames later, the new target is still flying: not shot.
                harness.waitFor(Duration.ofMillis(300));
                assertThat(probe(harness, target -> target.getOpacity() == 1 && flash(target) == 0))
                    .as("the next target is not shot by the pointer resting where the previous one was shot").isTrue();
            } finally {
                parkPointer(harness);
            }
        }
    }

    /** Puts the pointer on a target away from the cage until it shoots one, marks it and returns its translation. */
    private static double[] shootOneWithThePointer(GameHarness harness) {
        for (int attempt = 0; attempt < 20; attempt++) {
            boolean aimed = FxToolkit.call(() -> {
                Optional<Node> target = targets(harness).filter(node -> node.getOpacity() == 1
                    && Math.hypot(node.getTranslateX(), node.getTranslateY()) > AWAY_FROM_CAGE).findFirst();
                target.ifPresent(node -> {
                    var bounds = node.localToScreen(node.getBoundsInLocal());
                    new Robot().mouseMove(bounds.getCenterX(), bounds.getCenterY());
                });
                return target.isPresent();
            });
            if (!aimed) {
                harness.waitFor(Duration.ofMillis(200));
                continue;
            }
            try {
                harness.waitUntil(() -> FxToolkit.call(() -> targets(harness).anyMatch(node -> flash(node) == 1)),
                    Duration.ofSeconds(1), "a target to be shot by the pointer");
            } catch (AssertionError missed) {
                continue; // the target flew away before the pointer arrived
            }
            return FxToolkit.call(() -> {
                Node shot = targets(harness).filter(node -> flash(node) == 1).findFirst().orElseThrow();
                shot.getProperties().put(PROBE, true);
                return new double[] {shot.getTranslateX(), shot.getTranslateY()};
            });
        }
        throw new AssertionError("The pointer never shot a target");
    }

    private static Stream<Node> targets(GameHarness harness) {
        return harness.context().root().lookupAll("." + ShooterBoard.TARGET_STYLE).stream();
    }

    /** Opacity of the flash shown on a shot target (its last picture). */
    private static double flash(Node target) {
        return ((Parent) target).getChildrenUnmodifiable().getLast().getOpacity();
    }

    private static boolean probe(GameHarness harness, Predicate<Node> test) {
        return FxToolkit.call(() -> {
            Optional<Node> target = targets(harness).filter(node -> node.getProperties().containsKey(PROBE))
                .findFirst();
            return target.isPresent() && test.test(target.get());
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
