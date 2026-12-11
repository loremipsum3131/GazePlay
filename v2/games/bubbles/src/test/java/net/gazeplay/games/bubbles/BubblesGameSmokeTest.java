package net.gazeplay.games.bubbles;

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

/** Plays each variant for real, pops a bubble with the gaze, and checks that nothing leaks afterwards. */
@Tag("fx")
class BubblesGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);

    private static boolean isBubble(Node node) {
        return node.getStyleClass().contains("bubble");
    }

    @ParameterizedTest
    @EnumSource(BubblesVariant.class)
    void lookingAtABubblePopsIt(BubblesVariant variant) {
        try (GameHarness harness = GameHarness.launch(BubblesGame.class, variant, FAST)) {
            harness.fixate(BubblesGameSmokeTest::isBubble, Duration.ofMillis(1500));

            assertThat(harness.goalsReached()).isPositive();
        }
    }

    /** v1: moving bubbles pop as soon as the gaze enters them, whatever the fixation length. */
    @Test
    void movingBubblesPopAtOnce() {
        Settings slowFixation = new Settings(Duration.ofSeconds(10), 1, 0, 0, false, BackgroundStyle.DARK, 100,
            Locale.ENGLISH);
        try (GameHarness harness = GameHarness.launch(BubblesGame.class, BubblesVariant.TOP, slowFixation)) {
            harness.fixate(BubblesGameSmokeTest::isBubble, Duration.ofMillis(250));

            assertThat(harness.goalsReached()).isPositive();
        }
    }

    /** FIX: the bubble grows around its centre, so an imprecise gaze (0.7 radius off) still pops it. */
    @Test
    void fixedBubblePopsWithAnOffCentreGaze() {
        try (GameHarness harness = GameHarness.launch(BubblesGame.class, BubblesVariant.FIX, FAST)) {
            harness.fixate(BubblesGameSmokeTest::isBubble, 0.5, 0.5, Duration.ofMillis(1500));

            assertThat(harness.goalsReached()).isPositive();
        }
    }

    @Test
    void lookingElsewherePopsNothing() {
        try (GameHarness harness = GameHarness.launch(BubblesGame.class, BubblesVariant.FIX, FAST)) {
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(800));

            assertThat(harness.goalsReached()).isZero();
        }
    }
}
