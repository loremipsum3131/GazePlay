package net.gazeplay.games.slidingpuzzle;

import javafx.scene.Node;
import javafx.scene.paint.ImagePattern;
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
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays the sliding puzzle for real with a simulated gaze (the eye tracker channel), for every variant, then checks
 * that nothing leaks. The display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class SlidingPuzzleGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @ParameterizedTest
    @EnumSource(PuzzleVariant.class)
    void lookingAtATileNextToTheEmptySquareSlidesIt(PuzzleVariant variant) {
        try (GameHarness harness = GameHarness.launch(SlidingPuzzleGame.class, variant, FAST)) {
            assertThat(picturesLoaded(harness)).isTrue();
            int movable = movableTiles(harness);
            assertThat(movable).isBetween(2, 4);
            // v1 onGameStarted(2000): the mouse is ignored for 2 s, not the eye tracker.
            assertThat(rootDisabled(harness)).isTrue();

            int tile = firstMovableTile(harness);
            double[] tileBefore = position(harness, tile);
            double[] emptyBefore = position(harness, 9);
            harness.fixate(node -> isTile(node, tile), FIXATION);
            harness.waitUntil(() -> samePlace(position(harness, tile), emptyBefore)
                && samePlace(position(harness, 9), tileBefore), TIMEOUT, "the tile and the empty square to swap");
            harness.lookAway();
            assertThat(gaugeShown(harness)).isFalse();
            assertThat(movableTiles(harness)).isBetween(2, 4);
            assertThat(isMovable(harness, tile)).isTrue();
        }
    }

    @Test
    void tilesAwayFromTheEmptySquareDoNotMove() {
        try (GameHarness harness = GameHarness.launch(SlidingPuzzleGame.class, PuzzleVariant.NUMBERS, FAST)) {
            int tile = firstFixedTile(harness);
            double[] before = position(harness, tile);
            harness.fixate(node -> isTile(node, tile), FIXATION);
            harness.lookAway();
            assertThat(position(harness, tile)).containsExactly(before);
            assertThat(gaugeShown(harness)).isFalse();
        }
    }

    @Test
    void aShortGlanceShowsTheGaugeOnly() {
        try (GameHarness harness = GameHarness.launch(SlidingPuzzleGame.class, PuzzleVariant.FISH, FAST)) {
            int tile = firstMovableTile(harness);
            double[] before = position(harness, tile);
            harness.fixate(node -> isTile(node, tile), Duration.ofMillis(200));
            assertThat(gaugeShown(harness)).isTrue();
            harness.lookAway();
            assertThat(gaugeShown(harness)).isFalse();
            assertThat(position(harness, tile)).containsExactly(before);
        }
    }

    private static boolean isTile(Node node, int tile) {
        return (SlidingPuzzleGame.TILE_STYLE + "-" + tile).equals(node.getId());
    }

    private static boolean samePlace(double[] a, double[] b) {
        return Math.abs(a[0] - b[0]) < 0.5 && Math.abs(a[1] - b[1]) < 0.5;
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static Rectangle tile(GameHarness harness, int tile) {
        return (Rectangle) harness.context().root().lookup("#" + SlidingPuzzleGame.TILE_STYLE + "-" + tile);
    }

    private static double[] position(GameHarness harness, int tile) {
        return FxToolkit.call(() -> new double[] {tile(harness, tile).getX(), tile(harness, tile).getY()});
    }

    private static boolean isMovable(GameHarness harness, int tile) {
        return FxToolkit.call(() -> !tile(harness, tile).isDisable());
    }

    private static int movableTiles(GameHarness harness) {
        int count = 0;
        for (int tile = 1; tile < 9; tile++) {
            if (isMovable(harness, tile)) {
                count++;
            }
        }
        return count;
    }

    private static int firstMovableTile(GameHarness harness) {
        for (int tile = 1; tile < 9; tile++) {
            if (isMovable(harness, tile)) {
                return tile;
            }
        }
        throw new AssertionError("no movable tile");
    }

    private static int firstFixedTile(GameHarness harness) {
        for (int tile = 1; tile < 9; tile++) {
            if (!isMovable(harness, tile)) {
                return tile;
            }
        }
        throw new AssertionError("no fixed tile");
    }

    private static boolean gaugeShown(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + SlidingPuzzleGame.GAUGE_STYLE).stream()
            .anyMatch(gauge -> gauge.getOpacity() > 0));
    }

    private static boolean rootDisabled(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().isDisable());
    }

    private static boolean picturesLoaded(GameHarness harness) {
        return FxToolkit.call(() -> {
            for (int tile = 1; tile <= 9; tile++) {
                if (!(tile(harness, tile).getFill() instanceof ImagePattern pattern) || pattern.getImage().isError()) {
                    return false;
                }
            }
            return true;
        });
    }
}
