package net.gazeplay.games.scratchcard;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Scratches the card for real with a simulated gaze, then checks that nothing leaks. */
@Tag("fx")
class ScratchCardGameSmokeTest {

    private static final int BLOCKS = 100 * 100;

    private static Settings settings(BackgroundStyle style) {
        return new Settings(Duration.ofMillis(400), 1, 0, 0, true, style, 100, Locale.ENGLISH);
    }

    private static boolean isScratchArea(Node node) {
        return node.getStyleClass().contains("scratchcard-area");
    }

    /** The blocks of the card. JavaFX thread. */
    private static List<Rectangle> blocks(GameHarness harness) {
        Parent group = (Parent) harness.context().root().getChildrenUnmodifiable().stream()
            .filter(node -> node.getStyleClass().contains("scratchcard-blocks")).findFirst().orElseThrow();
        return group.getChildrenUnmodifiable().stream().map(Rectangle.class::cast).toList();
    }

    private static int visibleBlocks(GameHarness harness) {
        return FxToolkit.call(() -> (int) blocks(harness).stream().filter(Node::isVisible).count());
    }

    private static Paint blockFill(GameHarness harness) {
        return FxToolkit.call(() -> blocks(harness).getFirst().getFill());
    }

    @ParameterizedTest
    @EnumSource(BackgroundStyle.class)
    void theCardHasTheColourOfTheBackground(BackgroundStyle style) {
        try (GameHarness harness = GameHarness.launch(ScratchCardGame.class, NoVariant.DEFAULT, settings(style))) {
            // A still pointer of the display over the window may scratch one disc (mouse channel).
            assertThat(visibleBlocks(harness)).isBetween(BLOCKS - 315, BLOCKS);
            assertThat(blockFill(harness)).isEqualTo(style == BackgroundStyle.LIGHT ? Color.WHITE : Color.BLACK);
        }
    }

    @Test
    void aGlanceScratchesADiscWithoutFixation() {
        try (GameHarness harness = GameHarness.launch(ScratchCardGame.class, NoVariant.DEFAULT,
            settings(BackgroundStyle.DARK))) {
            // The pointer of the display may already have scratched where it stands (mouse channel).
            harness.waitFor(Duration.ofMillis(300));
            int before = visibleBlocks(harness);

            harness.fixate(ScratchCardGameSmokeTest::isScratchArea, Duration.ofMillis(30));

            // The v1 trail around the block looked at: 315 blocks in the middle of the card.
            assertThat(before - visibleBlocks(harness)).isEqualTo(315);
            assertThat(harness.goalsReached()).isZero();
        }
    }

    @Test
    void scratchingMostOfTheCardWinsAndANewCardFollows() {
        try (GameHarness harness = GameHarness.launch(ScratchCardGame.class, NoVariant.DEFAULT,
            settings(BackgroundStyle.DARK))) {
            // Stops at the win: on a loaded machine, scanning on would outlast the 7 s transition and scratch the
            // next card.
            scan:
            for (double y = -0.9; y <= 0.9; y += 0.3) {
                for (double x = -0.9; x <= 0.9; x += 0.3) {
                    harness.fixate(ScratchCardGameSmokeTest::isScratchArea, x, y, Duration.ofMillis(20));
                    if (harness.goalsReached() > 0) {
                        break scan;
                    }
                }
            }

            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(visibleBlocks(harness)).as("the whole picture shows once the card is won").isZero();

            // The win transition lasts about 7 s, then a new card covers a new picture.
            harness.lookAway();
            harness.waitFor(Duration.ofSeconds(9));
            assertThat(visibleBlocks(harness)).isBetween(BLOCKS - 315, BLOCKS);
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }
}
