package net.gazeplay.games.space;

import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import net.gazeplay.games.space.logic.Highscores;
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
 * Plays in a 1280 x 800 window: the spaceship goes towards the point looked at and fires; looking under a shot of the
 * aliens brings the spaceship under it and ends the game; the end menu shows the score and the best score, read from
 * the v1 file the first time and saved for the profile; the restart button starts a new game.
 */
@Tag("fx")
class SpaceGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    private static final Duration ENEMY_SHOT = Duration.ofSeconds(60);

    @TempDir
    Path profile;

    @ParameterizedTest
    @EnumSource(SpaceVariant.class)
    void theSpaceshipFollowsTheGazeAndFires(SpaceVariant variant) {
        try (GameHarness harness = GameHarness.launch(SpaceGame.class, variant, SETTINGS)) {
            assertThat(count(harness, SpaceGame.ALIEN_STYLE)).isEqualTo(10);
            harness.fixatePoint(SpaceGameSmokeTest::isOverlay, 200, 700, Duration.ofMillis(200));
            harness.waitUntil(() -> Math.abs(shipX(harness) + 1280 / 16.0 - 200) <= 6, Duration.ofSeconds(10),
                "the spaceship to come under the gaze");
            harness.waitUntil(() -> count(harness, SpaceGame.SHOT_STYLE) > 0, Duration.ofSeconds(5), "a shot");
        }
    }

    @Test
    void aShotOfTheAliensEndsTheGameAndTheBestScoresAreKept() throws IOException {
        Path v1File = profile.resolve("statistics").resolve("space-game").resolve("highscore.dat");
        Files.createDirectories(v1File.getParent());
        Files.writeString(v1File, "1000:2000:3000:", StandardCharsets.UTF_8);
        int score;
        try (GameHarness harness = GameHarness.launch(SpaceGame.class, SpaceVariant.NORMAL, SETTINGS,
            GameHarness.Options.DEFAULT.withProfileDirectory(profile))) {
            assertThat(menuShown(harness)).isFalse();
            harness.waitUntil(() -> count(harness, SpaceGame.ENEMY_SHOT_STYLE) > 0, ENEMY_SHOT, "an alien to fire");
            // The spaceship waits under the shot.
            double x = enemyShotCentre(harness);
            harness.fixatePoint(SpaceGameSmokeTest::isOverlay, x, 700, Duration.ofSeconds(1));
            harness.waitUntil(() -> menuShown(harness), Duration.ofSeconds(20), "the shot to reach the spaceship");

            score = Integer.parseInt(text(harness, SpaceGame.SCORE_STYLE));
            assertThat(text(harness, SpaceGame.FINAL_SCORE_STYLE))
                .isEqualTo("Score: " + score + "\nHighscore: " + Math.max(3000, score) + "\n"
                    + (score >= 3000 ? "New highscore!" : ""));
            assertThat(count(harness, SpaceGame.SHIP_STYLE)).isZero();

            harness.fixate(SpaceGameSmokeTest::isRestart, Duration.ofSeconds(1));
            harness.waitUntil(() -> !menuShown(harness), Duration.ofSeconds(5), "a new game");
            assertThat(count(harness, SpaceGame.SHIP_STYLE)).isEqualTo(1);
            // The spaceship follows the gaze again without the gaze leaving the game area: a full-screen area is
            // never left, so its registration must be renewed.
            harness.fixatePoint(SpaceGameSmokeTest::isOverlay, 200, 700, Duration.ofSeconds(1));
            harness.waitUntil(() -> Math.abs(shipX(harness) + 1280 / 16.0 - 200) <= 6, Duration.ofSeconds(3),
                "the spaceship to come under the gaze after the restart");
        }
        Path saved = profile.resolve("data").resolve("space").resolve("highscores.txt");
        assertThat(Files.readString(saved, StandardCharsets.UTF_8))
            .isEqualTo(Highscores.parse("1000:2000:3000:").record(score).format());
        assertThat(Files.readString(v1File, StandardCharsets.UTF_8)).isEqualTo("1000:2000:3000:");
    }

    private static boolean isOverlay(Node node) {
        return node.getStyleClass().contains(SpaceGame.OVERLAY_STYLE);
    }

    private static boolean isRestart(Node node) {
        return node.getStyleClass().contains(SpaceGame.RESTART_STYLE);
    }

    private static double shipX(GameHarness harness) {
        return FxToolkit.call(() -> ((Rectangle) first(harness.context().root(),
            n -> n.getStyleClass().contains(SpaceGame.SHIP_STYLE))).getX());
    }

    private static double enemyShotCentre(GameHarness harness) {
        return FxToolkit.call(() -> {
            Rectangle shot = (Rectangle) first(harness.context().root(),
                n -> n.getStyleClass().contains(SpaceGame.ENEMY_SHOT_STYLE));
            return shot.getX() + shot.getWidth() / 2;
        });
    }

    private static boolean menuShown(GameHarness harness) {
        return FxToolkit.call(() -> {
            Node restart = first(harness.context().root(), SpaceGameSmokeTest::isRestart);
            return restart.getOpacity() == 1 && !restart.isDisabled();
        });
    }

    private static String text(GameHarness harness, String style) {
        return FxToolkit.call(() -> ((Text) first(harness.context().root(),
            n -> n.getStyleClass().contains(style))).getText());
    }

    private static int count(GameHarness harness, String style) {
        return FxToolkit.call(() -> count(harness.context().root(), n -> n.getStyleClass().contains(style)));
    }

    private static int count(Node node, Predicate<Node> filter) {
        int found = filter.test(node) ? 1 : 0;
        if (node instanceof javafx.scene.Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found += count(child, filter);
            }
        }
        return found;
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
