package net.gazeplay.games.egg;

import javafx.scene.Node;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.egg.logic.Hatching;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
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

/** Plays both egg games for real with a simulated gaze, for every variant, then checks that nothing leaks. */
@Tag("fx")
class EggGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);

    private static boolean isTarget(Node node) {
        return node.getStyleClass().contains("egg-target");
    }

    @ParameterizedTest
    @EnumSource(EggVariant.class)
    void lookingAtTheEggHatchesItInTheVariantSteps(EggVariant variant) {
        playThrough(EggGame.class, variant);
    }

    @ParameterizedTest
    @EnumSource(EggVariant.class)
    void thePersonalizedEggHatchesInTheVariantSteps(EggVariant variant) {
        playThrough(PersonalizeEggGame.class, variant);
    }

    private static void playThrough(Class<? extends Game<EggVariant>> game, EggVariant variant) {
        try (GameHarness harness = GameHarness.launch(game, variant, FAST)) {
            assertThat(look(harness)).isEqualTo(new Look(1, 1, 0, false));
            assertThat(hatchedPictureLoaded(harness)).isTrue();
            Hatching expected = new Hatching(variant.steps(), variant.shrink());
            for (int step = 1; step <= variant.steps(); step++) {
                harness.fixate(EggGameSmokeTest::isTarget, FIXATION);
                expected.fixationCompleted();
                assertThat(harness.goalsReached()).isEqualTo(step);
                if (step < variant.steps()) {
                    // Gauge full and still shown until the gaze leaves (v1).
                    assertThat(look(harness)).isEqualTo(
                        new Look(expected.topShellOpacity(), expected.shellScale(), 0, true));
                } else {
                    assertThat(look(harness).pictureOpacity()).isEqualTo(1);
                    assertThat(look(harness).gaugeVisible()).isFalse();
                }
                harness.lookAway();
                assertThat(look(harness).gaugeVisible()).isFalse();
            }
            assertThat(harness.context().stats().goalsToReach()).isEqualTo(variant.steps());

            // Once hatched, further fixations count nothing.
            harness.fixate(EggGameSmokeTest::isTarget, FIXATION);
            assertThat(harness.goalsReached()).isEqualTo(variant.steps());
        }
    }

    @Test
    void aShortGlanceDoesNothingAndLeavingCancelsTheFixation() {
        try (GameHarness harness = GameHarness.launch(EggGame.class, EggVariant.CLASSIC_3, FAST)) {
            harness.fixate(EggGameSmokeTest::isTarget, Duration.ofMillis(200));
            assertThat(look(harness).gaugeVisible()).isTrue();
            harness.lookAway();
            harness.fixate(EggGameSmokeTest::isTarget, Duration.ofMillis(200));
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(400));

            assertThat(harness.goalsReached()).isZero();
            assertThat(look(harness)).isEqualTo(new Look(1, 1, 0, false));
        }
    }

    @Test
    void theRoundEndsAfterTheHatchAndTheWinTransition() {
        try (GameHarness harness = GameHarness.launch(EggGame.class, EggVariant.CLASSIC_2, FAST)) {
            harness.fixate(EggGameSmokeTest::isTarget, FIXATION);
            harness.lookAway();
            harness.fixate(EggGameSmokeTest::isTarget, FIXATION);
            harness.lookAway();
            // v1: 2 s pause, then the win transition (about 7 s).
            harness.waitFor(Duration.ofMillis(1500));
            assertThat(harness.ended()).isFalse();
            for (int i = 0; i < 100 && !harness.ended(); i++) {
                harness.waitFor(Duration.ofMillis(200));
            }
            assertThat(harness.ended()).isTrue();
        }
    }

    /** What the player sees. */
    private record Look(double intactShellOpacity, double shellScale, double pictureOpacity, boolean gaugeVisible) {
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.
    private static Look look(GameHarness harness) {
        Node intact = harness.find(node -> node.getStyleClass().contains("egg-intact-shell"));
        Node cracked = harness.find(node -> node.getStyleClass().contains("egg-cracked-shell"));
        Node picture = harness.find(EggGameSmokeTest::isTarget);
        Node gauge = harness.find(node -> node.getStyleClass().contains("egg-gauge"));
        return FxToolkit.call(() -> {
            assertThat(cracked.getScaleX()).isEqualTo(intact.getScaleX());
            assertThat(cracked.getScaleY()).isEqualTo(intact.getScaleY());
            return new Look(intact.getOpacity(), intact.getScaleX(), picture.getOpacity(), gauge.isVisible());
        });
    }

    private static boolean hatchedPictureLoaded(GameHarness harness) {
        Node picture = harness.find(EggGameSmokeTest::isTarget);
        return FxToolkit.call(() -> ((Rectangle) picture).getFill() instanceof ImagePattern pattern
            && !pattern.getImage().isError());
    }
}
