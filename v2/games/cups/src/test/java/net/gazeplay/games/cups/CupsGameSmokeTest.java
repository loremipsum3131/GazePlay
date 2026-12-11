package net.gazeplay.games.cups;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.ImageView;
import javafx.scene.robot.Robot;
import javafx.scene.shape.Circle;
import javafx.stage.Window;
import net.gazeplay.games.cups.logic.CupLayout;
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
import static org.assertj.core.api.Assertions.within;

/**
 * Plays cups and balls for real with a simulated gaze, for every variant, then checks that nothing leaks. The
 * display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class CupsGameSmokeTest {

    /** Short fixation; animation speed 8: a move of the shuffle lasts 125 ms (the show and the pause do not scale). */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 8, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);

    @ParameterizedTest
    @EnumSource(CupsVariant.class)
    void nothingCanBeChosenDuringTheShuffleThenOnlyTheRightCupCounts(CupsVariant variant) {
        try (GameHarness harness = GameHarness.launch(CupsGame.class, variant, FAST)) {
            parkPointer(harness);
            assertThat(cupCount(harness)).isEqualTo(variant.cups());
            assertThat(pictureLoaded(harness)).isTrue();
            assertThat(ballVisible(harness)).isTrue();
            assertThat(enabledCups(harness)).isZero();

            // The first show: the cup hiding the ball rises and comes down; it cannot be chosen.
            int shown = ballCup(harness);
            harness.fixate(node -> isCup(node, shown), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isZero();
            assertThat(enabledCups(harness)).isZero();

            // The shuffle (the ball is hidden), then the 2 s pause: still nothing can be chosen.
            waitUntil(harness, () -> !ballVisible(harness), "the end of the first show");
            harness.fixate(node -> isCup(node, shown), FIXATION);
            harness.lookAway();
            assertThat(enabledCups(harness)).isZero();
            assertThat(harness.goalsReached()).isZero();

            waitUntil(harness, () -> enabledCups(harness) == variant.cups(), "the cups to become selectable");
            int right = ballCup(harness);
            int wrong = (right + 1) % variant.cups();

            // A wrong cup opens and stays open; nothing counts.
            harness.fixate(node -> isCup(node, wrong), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isZero();
            assertThat(isEnabled(harness, wrong)).isFalse();
            assertThat(ballVisible(harness)).isFalse();
            waitUntil(harness, () -> openCups(harness) == 1, "the wrong cup to open");
            assertThat(lift(harness, wrong)).isCloseTo(-CupLayout.LIFT, within(0.5));

            // The right cup: one goal, the ball appears, every cup opens.
            harness.fixate(node -> isCup(node, right), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(ballVisible(harness)).isTrue();
            assertThat(enabledCups(harness)).isZero();
            waitUntil(harness, () -> openCups(harness) == variant.cups(), "every cup to open");
        }
    }

    @Test
    void aShortGlanceDoesNothing() {
        try (GameHarness harness = GameHarness.launch(CupsGame.class, CupsVariant.CUPS_3, FAST)) {
            parkPointer(harness);
            waitUntil(harness, () -> enabledCups(harness) == 3, "the cups to become selectable");
            int right = ballCup(harness);
            harness.fixate(node -> isCup(node, right), Duration.ofMillis(200));
            assertThat(gaugeShown(harness, right)).isTrue();
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(400));

            assertThat(gaugeShown(harness, right)).isFalse();
            assertThat(harness.goalsReached()).isZero();
            assertThat(enabledCups(harness)).isEqualTo(3);
        }
    }

    @Test
    void aNewRoundStartsAfterTheWinTransition() {
        try (GameHarness harness = GameHarness.launch(CupsGame.class, CupsVariant.CUPS_3, FAST)) {
            parkPointer(harness);
            waitUntil(harness, () -> enabledCups(harness) == 3, "the cups to become selectable");
            int right = ballCup(harness);
            harness.fixate(node -> isCup(node, right), FIXATION);
            // Looks away during the win transition (about 7 s).
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);

            waitUntil(harness, () -> openCups(harness) == 3, "every cup to open");
            waitUntil(harness, () -> openCups(harness) == 0, "a new round");
            assertThat(harness.ended()).isFalse();
            assertThat(enabledCups(harness)).isZero();
            assertThat(ballVisible(harness)).isTrue();

            waitUntil(harness, () -> enabledCups(harness) == 3, "the cups of the new round to become selectable");
            int next = ballCup(harness);
            harness.fixate(node -> isCup(node, (next + 2) % 3), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(1);
            harness.fixate(node -> isCup(node, next), FIXATION);
            harness.lookAway();
            assertThat(harness.goalsReached()).isEqualTo(2);
            assertThat(harness.ended()).isFalse();
        }
    }

    private static boolean isCup(Node node, int index) {
        return (CupsBoard.CUP_STYLE + "-" + index).equals(node.getId());
    }

    private static void waitUntil(GameHarness harness, java.util.function.BooleanSupplier condition, String what) {
        for (int i = 0; i < 300 && !condition.getAsBoolean(); i++) {
            harness.waitFor(Duration.ofMillis(50));
        }
        assertThat(condition.getAsBoolean()).as("waiting for " + what).isTrue();
    }

    private static void parkPointer(GameHarness harness) {
        FxToolkit.run(() -> {
            Window window = harness.context().root().getScene().getWindow();
            new Robot().mouseMove(window.getX() + window.getWidth() + 50, window.getY() + window.getHeight() + 50);
        });
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static int cupCount(GameHarness harness) {
        return FxToolkit.call(() -> count(harness.context().root(), false));
    }

    private static int enabledCups(GameHarness harness) {
        return FxToolkit.call(() -> count(harness.context().root(), true));
    }

    private static int count(Node node, boolean enabledOnly) {
        int found = node.getStyleClass().contains(CupsBoard.CUP_STYLE) && !(enabledOnly && node.isDisable()) ? 1 : 0;
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found += count(child, enabledOnly);
            }
        }
        return found;
    }

    /** Cups risen by the full lift (open). */
    private static int openCups(GameHarness harness) {
        return FxToolkit.call(() -> {
            int open = 0;
            for (Node node : harness.context().root().getChildren()) {
                if (node.getStyleClass().contains(CupsBoard.CUP_STYLE)
                    && Math.abs(node.getTranslateY() + CupLayout.LIFT) < 0.5) {
                    open++;
                }
            }
            return open;
        });
    }

    private static double lift(GameHarness harness, int index) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + CupsBoard.CUP_STYLE + "-" + index)
            .getTranslateY());
    }

    private static boolean isEnabled(GameHarness harness, int index) {
        return FxToolkit.call(() -> !harness.context().root().lookup("#" + CupsBoard.CUP_STYLE + "-" + index)
            .isDisable());
    }

    /** The cup whose column holds the ball (the cups stand on one row when this is called). */
    private static int ballCup(GameHarness harness) {
        return FxToolkit.call(() -> {
            Circle ball = (Circle) harness.context().root().lookup("." + CupsBoard.BALL_STYLE);
            int found = -1;
            for (Node node : harness.context().root().getChildren()) {
                if (node.getStyleClass().contains(CupsBoard.CUP_STYLE)
                    && node.getBoundsInParent().getMinX() <= ball.getCenterX()
                    && ball.getCenterX() <= node.getBoundsInParent().getMaxX()) {
                    assertThat(found).as("a single cup over the ball").isEqualTo(-1);
                    found = Integer.parseInt(node.getId().substring(CupsBoard.CUP_STYLE.length() + 1));
                }
            }
            assertThat(found).as("a cup over the ball").isNotNegative();
            return found;
        });
    }

    private static boolean ballVisible(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + CupsBoard.BALL_STYLE).isVisible());
    }

    private static boolean gaugeShown(GameHarness harness, int index) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + CupsBoard.GAUGE_STYLE + "-" + index)
            .isVisible());
    }

    private static boolean pictureLoaded(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + CupsBoard.CUP_STYLE) instanceof ImageView view
            && view.getImage() != null && !view.getImage().isError());
    }
}
