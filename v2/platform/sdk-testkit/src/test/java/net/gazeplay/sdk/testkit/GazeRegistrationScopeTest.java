package net.gazeplay.sdk.testkit;

import javafx.scene.shape.Rectangle;
import net.gazeplay.core.session.GameSession;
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

/** A registration closed by the game leaves the scope: a new target per round never makes the scope grow. */
@Tag("fx")
class GazeRegistrationScopeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(300), 1, 0, 0, false,
        BackgroundStyle.DARK, 100, Locale.ENGLISH);

    @GazePlayGame(id = "rounds", category = GameCategory.SELECTION)
    public static final class ManyRoundsGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            Rectangle target = new Rectangle(10, 10);
            context.root().getChildren().add(target);
            for (int round = 0; round < 500; round++) {
                context.gaze().onGaze(target, (type, x, y) -> { }).close();
                context.gaze().onDwell(target, () -> { }).close();
            }
        }
    }

    @Test
    void closedRegistrationsLeaveTheScope() {
        try (GameHarness harness = GameHarness.launch(ManyRoundsGame.class, NoVariant.DEFAULT, SETTINGS)) {
            assertThat(scopeSize(harness)).isLessThan(10);
        }
    }

    private static int scopeSize(GameHarness harness) {
        return FxToolkit.call(() -> ((GameSession) harness.context()).scopeSize());
    }
}
