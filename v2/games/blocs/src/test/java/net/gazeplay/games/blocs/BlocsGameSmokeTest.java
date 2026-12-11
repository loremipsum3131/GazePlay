package net.gazeplay.games.blocs;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Removes the blocks for real with a simulated gaze, then checks that nothing leaks. */
@Tag("fx")
class BlocsGameSmokeTest {

    private static final Settings SETTINGS =
        new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100, Locale.ENGLISH);

    private static boolean isGazeArea(Node node) {
        return node.getStyleClass().contains("blocs-area");
    }

    /** The blocks of the grid. JavaFX thread. */
    private static List<Rectangle> blocks(GameHarness harness) {
        Parent group = (Parent) harness.context().root().getChildrenUnmodifiable().stream()
            .filter(node -> node.getStyleClass().contains("blocs-blocks")).findFirst().orElseThrow();
        return group.getChildrenUnmodifiable().stream().map(Rectangle.class::cast).toList();
    }

    private static int visibleBlocks(GameHarness harness) {
        return FxToolkit.call(() -> (int) blocks(harness).stream().filter(Node::isVisible).count());
    }

    private static Set<Paint> blockFills(GameHarness harness) {
        return FxToolkit.call(() -> blocks(harness).stream().map(Rectangle::getFill).collect(Collectors.toSet()));
    }

    /** Looks at the centre of block ({@code column}, {@code line}) of a {@code size} x {@code size} grid. */
    private static void lookAtBlock(GameHarness harness, int size, int column, int line) {
        harness.fixate(BlocsGameSmokeTest::isGazeArea, (column + 0.5) / size * 2 - 1, (line + 0.5) / size * 2 - 1,
            Duration.ofMillis(30));
    }

    @ParameterizedTest
    @EnumSource(BlocsVariant.class)
    void eachBlockDisappearsAtAGlanceAndClearingThemAllWins(BlocsVariant variant) {
        int size = variant.size();
        try (GameHarness harness = GameHarness.launch(BlocsGame.class, variant, SETTINGS)) {
            // The pointer of the display may already have removed the block where it stands (mouse channel).
            assertThat(visibleBlocks(harness)).isBetween(size * size - 1, size * size);
            // Random opaque colours (v1 colors = true), not the background colour.
            Set<Paint> fills = blockFills(harness);
            assertThat(fills).hasSizeGreaterThan(1)
                .allSatisfy(fill -> assertThat(((Color) fill).getOpacity()).isEqualTo(1.0));

            harness.waitFor(Duration.ofMillis(300));
            int before = visibleBlocks(harness);
            lookAtBlock(harness, size, 0, 0);
            // Without fixation, only the block looked at (no trail).
            // (0 if the pointer of the display had already removed it).
            assertThat(visibleBlocks(harness)).isIn(before - 1, before);
            assertThat(FxToolkit.call(() -> blocks(harness).getFirst().isVisible())).as("block (0, 0)").isFalse();
            assertThat(harness.goalsReached()).isZero();

            // Stops at the win: on a loaded machine, looking on would outlast the 7 s transition.
            scan:
            for (int line = 0; line < size; line++) {
                for (int column = 0; column < size; column++) {
                    lookAtBlock(harness, size, column, line);
                    if (harness.goalsReached() > 0) {
                        break scan;
                    }
                }
            }
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(visibleBlocks(harness)).isZero();
            harness.lookAway();
        }
    }

    @Test
    void aNewPictureFollowsTheWinTransition() {
        try (GameHarness harness = GameHarness.launch(BlocsGame.class, BlocsVariant.SIZE_2X2, SETTINGS)) {
            Set<Paint> firstColours = blockFills(harness);
            scan:
            for (int line = 0; line < 2; line++) {
                for (int column = 0; column < 2; column++) {
                    lookAtBlock(harness, 2, column, line);
                    if (harness.goalsReached() > 0) {
                        break scan;
                    }
                }
            }
            assertThat(harness.goalsReached()).isEqualTo(1);

            // The win transition lasts about 7 s, then new blocks of new colours cover a new picture.
            harness.lookAway();
            harness.waitFor(Duration.ofSeconds(9));
            assertThat(visibleBlocks(harness)).isBetween(3, 4);
            assertThat(blockFills(harness)).isNotEqualTo(firstColours);
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    /** v1 onGameStarted(2000): the mouse is held back for 2 s after each picture, the eye tracker is not. */
    @Test
    void theGameAreaIgnoresTheMouseForTwoSecondsAfterEachPicture() {
        try (GameHarness harness = GameHarness.launch(BlocsGame.class, BlocsVariant.SIZE_3X3, SETTINGS_FOR_GUARD)) {
            assertThat(rootDisabled(harness)).isTrue();
            harness.waitFor(java.time.Duration.ofMillis(2300));
            assertThat(rootDisabled(harness)).isFalse();
        }
    }

    private static final net.gazeplay.sdk.Settings SETTINGS_FOR_GUARD = net.gazeplay.sdk.Settings.defaults();

    private static boolean rootDisabled(GameHarness harness) {
        return net.gazeplay.sdk.testkit.FxToolkit.call(() -> harness.context().root().isDisable());
    }
}
