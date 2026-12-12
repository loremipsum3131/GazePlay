package net.gazeplay.games.race;

import javafx.scene.Node;
import javafx.scene.control.Label;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays the frogs race for real with a simulated gaze, then checks that nothing leaks. The display's pointer (a gaze
 * channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class RaceGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);

    @Test
    void catchingTwoFliesMakesTheFrogJump() {
        try (GameHarness harness = GameHarness.launch(RaceGame.class, NoVariant.DEFAULT, FAST)) {
            assertThat(count(harness, RaceGame.FLY_STYLE)).isEqualTo(14);
            assertThat(count(harness, RaceGame.OPPONENT_STYLE)).isEqualTo(3);
            // v1 counted a goal for each new fly.
            assertThat(harness.goalsReached()).isEqualTo(14);

            catchOne(harness);
            assertThat(score(harness)).isEqualTo("1");
            assertThat(playerTranslation(harness)).isZero();
            catchOne(harness);
            assertThat(score(harness)).isEqualTo("2");
            // Two flies: one jump; each caught fly is replaced by a new one (another goal).
            harness.waitUntil(() -> playerTranslation(harness) > 0, Duration.ofSeconds(5), "the frog to jump");
            harness.waitUntil(() -> harness.goalsReached() >= 14 + 2 + 2, Duration.ofSeconds(5), "new flies");
            assertThat(count(harness, RaceGame.FLY_STYLE)).isEqualTo(14);
        }
    }

    /** Looks at a fly that is fully visible (not caught), briefly: a touch is enough. */
    private static void catchOne(GameHarness harness) {
        String before = score(harness);
        // The flies fade in at start and after each catch: wait until one is fully shown (slow under load).
        harness.waitUntil(() -> visibleFlies(harness) > 0, Duration.ofSeconds(5), "a fully shown fly");
        harness.fixate(RaceGameSmokeTest::isVisibleFly, Duration.ofMillis(100));
        harness.lookAway();
        harness.waitUntil(() -> !score(harness).equals(before), Duration.ofSeconds(2), "a fly to be caught");
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static boolean isVisibleFly(Node node) {
        return node.getStyleClass().contains(RaceGame.FLY_STYLE) && node.getOpacity() == 1 && node.getScaleX() < 1.2;
    }


    private static long visibleFlies(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + RaceGame.FLY_STYLE).stream()
            .filter(RaceGameSmokeTest::isVisibleFly).count());
    }

    private static int count(GameHarness harness, String style) {
        return FxToolkit.call(() -> harness.context().root().lookupAll("." + style).size());
    }

    private static String score(GameHarness harness) {
        return FxToolkit.call(() -> ((Label) harness.context().root().lookup("." + RaceGame.SCORE_STYLE)).getText());
    }

    private static double playerTranslation(GameHarness harness) {
        return FxToolkit.call(() -> {
            Node player = harness.context().root().lookup("." + RaceGame.PLAYER_STYLE);
            return player.getTranslateX();
        });
    }
}
