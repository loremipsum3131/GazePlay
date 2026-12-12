package net.gazeplay.games.biboulejump;

import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import net.gazeplay.games.biboulejump.logic.Highscores;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays in a 1280 x 800 window: Biboule goes towards the point looked at; kept on the left edge, it ends up falling
 * out of the screen; the end menu shows the score and the best score, read from the v1 file the first time and saved
 * for the profile; the restart button starts a new game.
 */
@Tag("fx")
class BibouleJumpGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration FALL = Duration.ofSeconds(60);

    @TempDir
    Path profile;

    @ParameterizedTest
    @EnumSource(BibouleJumpVariant.class)
    void bibouleFollowsTheGazeFallsAndRestarts(BibouleJumpVariant variant) throws IOException {
        Path v1File = profile.resolve("statistics").resolve("biboule-jump").resolve("highscores.dat");
        Files.createDirectories(v1File.getParent());
        Files.writeString(v1File, "1000:2000:3000:", StandardCharsets.UTF_8);
        int score;
        try (GameHarness harness = GameHarness.launch(BibouleJumpGame.class, variant, SETTINGS,
            GameHarness.Options.DEFAULT.withProfileDirectory(profile))) {
            double start = bibouleX(harness);
            assertThat(menuShown(harness)).isFalse();
            harness.fixatePoint(BibouleJumpGameSmokeTest::isOverlay, 1, 700, Duration.ofMillis(200));
            harness.waitUntil(() -> bibouleX(harness) < start - 50, FALL, "Biboule to go left");
            harness.waitUntil(() -> menuShown(harness), FALL, "Biboule to fall out of the screen");

            score = Integer.parseInt(text(harness, BibouleJumpGame.SCORE_STYLE));
            assertThat(text(harness, BibouleJumpGame.FINAL_SCORE_STYLE))
                .isEqualTo("Score: " + score + "\nHighscore: " + Math.max(3000, score) + "\n"
                    + (score >= 3000 ? "New highscore!" : ""));

            harness.fixate(BibouleJumpGameSmokeTest::isRestart, Duration.ofSeconds(1));
            harness.waitUntil(() -> !menuShown(harness), Duration.ofSeconds(5), "a new game");
            // The game area follows the gaze again (disabled during the end menu), without the gaze leaving it:
            // a full-screen area is never left, so its registration must be renewed.
            assertThat(overlayActive(harness)).isTrue();
            harness.fixatePoint(BibouleJumpGameSmokeTest::isOverlay, 1279, 400, Duration.ofSeconds(1));
            harness.waitUntil(() -> bibouleX(harness) > 700, Duration.ofSeconds(3),
                "Biboule to go right after the restart");
        }
        // v2 file written with the v1 scores and this one; the v1 file is never changed.
        Path saved = profile.resolve("data").resolve("biboulejump").resolve("highscores.txt");
        assertThat(Files.readString(saved, StandardCharsets.UTF_8))
            .isEqualTo(Highscores.parse("1000:2000:3000:").record(score).format());
        assertThat(Files.readString(v1File, StandardCharsets.UTF_8)).isEqualTo("1000:2000:3000:");
    }

    @Test
    void theScoresOfTheProfileComeBeforeThoseOfV1() throws IOException {
        Path v1File = profile.resolve("statistics").resolve("biboule-jump").resolve("highscores.dat");
        Files.createDirectories(v1File.getParent());
        Files.writeString(v1File, "1000:2000:3000:", StandardCharsets.UTF_8);
        Path saved = profile.resolve("data").resolve("biboulejump").resolve("highscores.txt");
        Files.createDirectories(saved.getParent());
        Files.writeString(saved, "4000:", StandardCharsets.UTF_8);
        try (GameHarness harness = GameHarness.launch(BibouleJumpGame.class, BibouleJumpVariant.NOT_MOVING, SETTINGS,
            GameHarness.Options.DEFAULT.withProfileDirectory(profile))) {
            harness.fixatePoint(BibouleJumpGameSmokeTest::isOverlay, 1, 700, Duration.ofMillis(200));
            harness.waitUntil(() -> menuShown(harness), FALL, "Biboule to fall out of the screen");
            assertThat(text(harness, BibouleJumpGame.FINAL_SCORE_STYLE)).contains("\nHighscore: 4000\n");
        }
    }

    private static boolean isOverlay(Node node) {
        return node.getStyleClass().contains(BibouleJumpGame.OVERLAY_STYLE);
    }

    private static boolean isRestart(Node node) {
        return node.getStyleClass().contains(BibouleJumpGame.RESTART_STYLE);
    }

    private static double bibouleX(GameHarness harness) {
        return FxToolkit.call(() -> ((Rectangle) first(harness.context().root(),
            n -> n.getStyleClass().contains(BibouleJumpGame.BIBOULE_STYLE))).getX());
    }

    private static boolean menuShown(GameHarness harness) {
        return FxToolkit.call(() -> {
            Node restart = first(harness.context().root(), BibouleJumpGameSmokeTest::isRestart);
            return restart.getOpacity() == 1 && !restart.isDisabled();
        });
    }

    private static boolean overlayActive(GameHarness harness) {
        return FxToolkit.call(() -> !first(harness.context().root(), BibouleJumpGameSmokeTest::isOverlay).isDisabled());
    }

    private static String text(GameHarness harness, String style) {
        return FxToolkit.call(() -> ((Text) first(harness.context().root(),
            n -> n.getStyleClass().contains(style))).getText());
    }

    private static Node first(Node node, Predicate<Node> filter) {
        if (filter.test(node)) {
            return node;
        }
        if (node instanceof javafx.scene.Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Node found = first(child, filter);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
