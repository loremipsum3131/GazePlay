package net.gazeplay.games.ninja;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Plays each variant for real, slices the target with the gaze, and checks that nothing leaks afterwards. */
@Tag("fx")
class NinjaGameSmokeTest {

    /**
     * Short fixation; very slow moves (the speed ratio only slows the moves, not the slice animation), so that the
     * simulated gaze, which follows layout moves but not translations, stays on the target.
     */
    private static final Settings SLOW_MOVES = new Settings(Duration.ofMillis(400), 0.02, 0, 0, true,
        BackgroundStyle.DARK, 100, Locale.ENGLISH);

    private static boolean isTarget(Node node) {
        return node.getStyleClass().contains("ninja-target");
    }

    private static boolean isFragment(Node node) {
        return node.getStyleClass().contains("ninja-fragment");
    }

    @ParameterizedTest
    @EnumSource(NinjaVariant.class)
    void fixatingTheTargetSlicesItAndANewRoundStarts(NinjaVariant variant) {
        try (GameHarness harness = GameHarness.launch(NinjaGame.class, variant, SLOW_MOVES)) {
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(1);

            harness.fixate(NinjaGameSmokeTest::isTarget, Duration.ofMillis(800));
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(fragmentsShown(harness)).isTrue();

            // The slice lasts about 2.1 s: a new fixation meanwhile does not count.
            harness.lookAway();
            harness.fixate(NinjaGameSmokeTest::isTarget, Duration.ofMillis(600));
            assertThat(harness.goalsReached()).isEqualTo(1);

            harness.lookAway();
            harness.waitFor(Duration.ofMillis(1800));
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(2);

            harness.fixate(NinjaGameSmokeTest::isTarget, Duration.ofMillis(800));
            assertThat(harness.goalsReached()).isEqualTo(2);
        }
    }

    @Test
    void aShortGlanceDoesNothing() {
        try (GameHarness harness = GameHarness.launch(NinjaGame.class, NinjaVariant.VERTICAL, SLOW_MOVES)) {
            harness.fixate(NinjaGameSmokeTest::isTarget, Duration.ofMillis(150));
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(500));

            assertThat(harness.goalsReached()).isZero();
        }
    }

    @ParameterizedTest
    @EnumSource(value = NinjaVariant.class, names = {"RANDOM", "HORIZONTAL", "DYNAMIC_RANDOM", "DYNAMIC_VERTICAL"})
    void theTargetMovesAtNormalSpeed(NinjaVariant variant) {
        Settings normal = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
            Locale.ENGLISH);
        try (GameHarness harness = GameHarness.launch(NinjaGame.class, variant, normal)) {
            double[] before = targetPosition(harness);
            harness.waitFor(Duration.ofMillis(500));

            assertThat(targetPosition(harness)).isNotEqualTo(before);
        }
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.
    private static boolean fragmentsShown(GameHarness harness) {
        Node fragment = harness.find(NinjaGameSmokeTest::isFragment);
        return net.gazeplay.sdk.testkit.FxToolkit.call(fragment::isVisible);
    }

    private static double[] targetPosition(GameHarness harness) {
        Node target = harness.find(NinjaGameSmokeTest::isTarget);
        // Read on the JavaFX thread: the bounds are computed lazily while a timeline moves the target.
        return net.gazeplay.sdk.testkit.FxToolkit.call(() -> {
            Bounds bounds = target.getBoundsInParent();
            return new double[] {bounds.getMinX(), bounds.getMinY()};
        });
    }
}
