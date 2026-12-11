package net.gazeplay.sdk.testkit;

import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** v1 playWinTransition then showRoundStats: about 7 s of "Bravo", then the round ends; nothing leaks. */
@Tag("fx")
class CelebrationTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(300), 1, 0, 0, false,
        BackgroundStyle.DARK, 100, Locale.ENGLISH);

    @GazePlayGame(id = "winner", category = GameCategory.SELECTION)
    public static final class WinnerGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            context.celebrate(context::endRound);
            context.celebrate(() -> {
                throw new AssertionError("a second celebration during the first one is ignored (v1)");
            });
        }
    }

    @Test
    void celebratesThenEndsTheRound() {
        try (GameHarness harness = GameHarness.launch(WinnerGame.class, NoVariant.DEFAULT, SETTINGS)) {
            harness.waitFor(Duration.ofSeconds(5));
            assertThat(harness.ended()).as("still celebrating after 5 s").isFalse();

            harness.waitFor(Duration.ofMillis(2800));
            assertThat(harness.ended()).as("round ended after about 7 s").isTrue();
        }
    }
}
