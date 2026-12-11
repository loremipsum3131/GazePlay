package net.gazeplay.games.bubbles;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Circle;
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

/** Portrait bubbles: same game as the coloured one, with pictures (GazePlay's defaults in tests). */
@Tag("fx")
class PortraitBubblesGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);

    private static boolean isBubble(Node node) {
        return node.getStyleClass().contains("bubble");
    }

    @ParameterizedTest
    @EnumSource(BubblesVariant.class)
    void lookingAtAPortraitBubblePopsIt(BubblesVariant variant) {
        try (GameHarness harness = GameHarness.launch(PortraitBubblesGame.class, variant, FAST)) {
            harness.fixate(PortraitBubblesGameSmokeTest::isBubble, Duration.ofMillis(1500));

            assertThat(harness.goalsReached()).isPositive();
        }
    }

    @Test
    void bubblesShowPictures() {
        try (GameHarness harness = GameHarness.launch(PortraitBubblesGame.class, BubblesVariant.FIX, FAST)) {
            assertThat(showsAPicture(harness)).isTrue();
        }
    }

    // Separate method: no reference to the game's nodes stays on the test's stack while close() checks leaks.
    private static boolean showsAPicture(GameHarness harness) {
        Group bubble = (Group) harness.find(PortraitBubblesGameSmokeTest::isBubble);
        return ((Circle) bubble.getChildren().getFirst()).getFill() instanceof ImagePattern pattern
            && !pattern.getImage().isError();
    }
}
