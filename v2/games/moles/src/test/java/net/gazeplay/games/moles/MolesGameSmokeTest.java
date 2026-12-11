package net.gazeplay.games.moles;

import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.ImagePattern;
import javafx.scene.robot.Robot;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.moles.logic.FieldLayout;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays whac-a-mole for real with a simulated gaze, for every variant, then checks that nothing leaks.
 *
 * <p>The mouse is a gaze channel (as in v1) and the display's pointer is never moved by these tests: wherever it
 * rests (the centre of the screen on xvfb), a mole coming out under it may be whacked by the mouse. The tests
 * therefore look at moles out of other holes, and judge the effect on the hole they looked at.
 */
@Tag("fx")
class MolesGameSmokeTest {

    /**
     * Short fixation; animation speed 0.25: a mole stays out 8 to 18 s (the speed only scales that delay, as in
     * v1), so that a loaded machine cannot make it go back while the test looks at it.
     */
    private static final Settings STEADY = settings(400, 0.25);
    /** Long fixation (1.5 s): a glance of 0.6 s shows the gauge, even on a loaded machine, without whacking. */
    private static final Settings PATIENT = settings(1500, 0.25);
    /** Animation speed 4: a mole stays out 0.5 to 1.1 s. */
    private static final Settings QUICK = settings(400, 4);
    private static final Duration FIXATION = Duration.ofMillis(700);

    private static Settings settings(long fixationMillis, double animationSpeed) {
        return new Settings(Duration.ofMillis(fixationMillis), animationSpeed, 0, 0, true, BackgroundStyle.DARK, 100,
            Locale.ENGLISH);
    }

    @ParameterizedTest
    @EnumSource(MolesVariant.class)
    void lookingAtAMoleOutWhacksIt(MolesVariant variant) {
        try (GameHarness harness = GameHarness.launch(MolesGame.class, variant, STEADY)) {
            // First draw at once: a mole starts rising, but cannot be looked at for 1.5 s.
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(1);
            assertThat(targetsOut(harness)).isZero();
            assertThat(harness.goalsReached()).isZero();

            String mole = waitForAMoleOut(harness);
            assertThat(pictureLoaded(harness, mole)).isTrue();
            int before = harness.goalsReached();

            harness.fixate(node -> mole.equals(node.getId()), FIXATION);

            // Whacked: back in its hole (it stays out at least 8 s here when nobody looks at it).
            assertThat(isOut(harness, mole)).isFalse();
            assertThat(harness.goalsReached()).isGreaterThan(before);
            assertThat(scoreText(harness)).isEqualTo("Score:" + harness.goalsReached());
            harness.lookAway();
            // More moles came out meanwhile (always one more while at most 3 are out).
            assertThat(harness.context().stats().goalsToReach()).isGreaterThan(3);
        }
    }

    @Test
    void aShortGlanceDoesNothing() {
        try (GameHarness harness = GameHarness.launch(MolesGame.class, MolesVariant.BIBOULE, PATIENT)) {
            String mole = waitForAMoleOut(harness);
            harness.fixate(node -> mole.equals(node.getId()), Duration.ofMillis(600));
            assertThat(gaugeShown(harness, mole)).isTrue();
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(300));

            assertThat(gaugeShown(harness, mole)).isFalse();
            assertThat(isOut(harness, mole)).isTrue();
            if (pointerHole(harness) < 0) {
                assertThat(harness.goalsReached()).isZero();
            }
        }
    }

    @Test
    void aMoleNotLookedAtGoesBackAndOthersComeOut() {
        try (GameHarness harness = GameHarness.launch(MolesGame.class, MolesVariant.BIBOULE, QUICK)) {
            String mole = waitForAMoleOut(harness);
            // Out for 2 to 4.5 s at speed 1: 0.5 to 1.1 s here.
            for (int i = 0; i < 40 && isOut(harness, mole); i++) {
                harness.waitFor(Duration.ofMillis(100));
            }
            assertThat(isOut(harness, mole)).isFalse();
            assertThat(harness.context().stats().goalsToReach()).isGreaterThan(3);
            if (pointerHole(harness) < 0) {
                assertThat(harness.goalsReached()).isZero();
            }
        }
    }

    /** Waits for a mole out of a hole the pointer is not on, and returns the id of its target. */
    private static String waitForAMoleOut(GameHarness harness) {
        int pointerHole = pointerHole(harness);
        for (int i = 0; i < 50; i++) {
            for (int hole = 0; hole < FieldLayout.HOLES; hole++) {
                String id = Mole.TARGET_STYLE + "-" + hole;
                if (hole != pointerHole && isOut(harness, id)) {
                    return id;
                }
            }
            harness.waitFor(Duration.ofMillis(100));
        }
        throw new AssertionError("No mole came out");
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    /** Hole whose mole, once out, would be under the display's pointer, or -1. */
    private static int pointerHole(GameHarness harness) {
        return FxToolkit.call(() -> {
            Pane root = harness.context().root();
            Point2D pointer = root.screenToLocal(new Robot().getMousePosition());
            if (pointer == null) {
                return -1;
            }
            FieldLayout field = new FieldLayout(root.getWidth(), root.getHeight());
            for (int hole = 0; hole < FieldLayout.HOLES; hole++) {
                double x = field.holeX(hole);
                double y = field.holeY(hole) - field.rise();
                // A margin: the pointer may rest on an edge.
                if (pointer.getX() >= x - 2 && pointer.getX() <= x + field.moleWidth() + 2
                    && pointer.getY() >= y - 2 && pointer.getY() <= y + field.moleHeight() + 2) {
                    return hole;
                }
            }
            return -1;
        });
    }

    private static int targetsOut(GameHarness harness) {
        return FxToolkit.call(() -> count(harness.context().root()));
    }

    private static int count(Node node) {
        int count = node.getStyleClass().contains(Mole.TARGET_STYLE) && !node.isDisable() ? 1 : 0;
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                count += count(child);
            }
        }
        return count;
    }

    /** Whether the target {@code id} is in the game area and enabled. */
    private static boolean isOut(GameHarness harness, String id) {
        return FxToolkit.call(() -> {
            Node node = harness.context().root().lookup("#" + id);
            return node != null && !node.isDisable();
        });
    }

    private static boolean pictureLoaded(GameHarness harness, String id) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id) instanceof Rectangle target
            && target.getFill() instanceof ImagePattern pattern && !pattern.getImage().isError());
    }

    private static String scoreText(GameHarness harness) {
        return FxToolkit.call(() -> ((Label) harness.context().root().lookup(".mole-score")).getText());
    }

    private static boolean gaugeShown(GameHarness harness, String moleId) {
        String gauge = moleId.replace(Mole.TARGET_STYLE, "mole-gauge");
        return FxToolkit.call(() -> harness.context().root().lookup("#" + gauge).isVisible());
    }
}
