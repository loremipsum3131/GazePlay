package net.gazeplay.games.creampie;

import javafx.scene.Node;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Plays creampie for real with a simulated gaze, then checks that nothing leaks. */
@Tag("fx")
class CreamPieGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);

    private static boolean isTarget(Node node) {
        return node.getStyleClass().contains("creampie-target");
    }

    @Test
    void fixatingThePortraitThrowsAPieAndANewPortraitAppears() {
        try (GameHarness harness = GameHarness.launch(CreamPieGame.class, NoVariant.DEFAULT, FAST)) {
            harness.fixate(CreamPieGameSmokeTest::isTarget, Duration.ofMillis(700));
            assertThat(harness.goalsReached()).isEqualTo(1);

            // The spin lasts 2 s; looking at it meanwhile must not count twice.
            harness.fixate(CreamPieGameSmokeTest::isTarget, Duration.ofMillis(900));
            assertThat(harness.goalsReached()).isEqualTo(1);

            harness.waitFor(Duration.ofMillis(1500));
            harness.lookAway();
            harness.fixate(CreamPieGameSmokeTest::isTarget, Duration.ofMillis(800));
            assertThat(harness.goalsReached()).isEqualTo(2);
            // One goal to reach per portrait shown: 2, or 3 if the second spin already ended (slow machines).
            assertThat(harness.context().stats().goalsToReach()).isBetween(2, 3);
        }
    }

    @Test
    void aShortGlanceDoesNothing() {
        try (GameHarness harness = GameHarness.launch(CreamPieGame.class, NoVariant.DEFAULT, FAST)) {
            harness.fixate(CreamPieGameSmokeTest::isTarget, Duration.ofMillis(150));
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(500));

            assertThat(harness.goalsReached()).isZero();
        }
    }
}
