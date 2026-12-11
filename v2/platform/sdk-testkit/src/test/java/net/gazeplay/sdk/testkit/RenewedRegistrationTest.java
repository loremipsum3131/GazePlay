package net.gazeplay.sdk.testkit;

import javafx.scene.shape.Rectangle;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.GazeRegistration;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A registration renewed while the gaze rests on its node is entered again: games that reuse a node (shooter)
 * rely on it to behave as v1, which created a new node, and so a new entry, for each target.
 */
@Tag("fx")
class RenewedRegistrationTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(300), 1, 0, 0, false,
        BackgroundStyle.DARK, 100, Locale.ENGLISH);
    static final AtomicInteger ENTRIES = new AtomicInteger();
    static volatile Runnable renew;

    @GazePlayGame(id = "renewed", category = GameCategory.SELECTION)
    public static final class RenewingGame implements Game<NoVariant> {
        private GazeRegistration registration;

        @Override
        public void start(GameContext context, NoVariant variant) {
            Rectangle target = new Rectangle(100, 100, 200, 200);
            target.getStyleClass().add("target");
            context.root().getChildren().add(target);
            renew = () -> {
                if (registration != null) {
                    registration.close();
                }
                registration = context.gaze().onGaze(target, (type, x, y) -> {
                    if (type == GazeEventType.ENTERED) {
                        ENTRIES.incrementAndGet();
                    }
                });
            };
            renew.run();
        }
    }

    @Test
    void aRegistrationRenewedUnderAStillGazeIsEnteredAgain() {
        ENTRIES.set(0);
        try (GameHarness harness = GameHarness.launch(RenewingGame.class, NoVariant.DEFAULT, SETTINGS)) {
            harness.fixatePoint(node -> node.getStyleClass().contains("target"), 200, 200, Duration.ofMillis(200));
            assertThat(ENTRIES).hasValue(1);

            FxToolkit.run(renew);
            harness.fixatePoint(node -> node.getStyleClass().contains("target"), 200, 200, Duration.ofMillis(200));

            assertThat(ENTRIES).hasValue(2);
            renew = null; // before close(): the harness checks that nothing keeps the game
        }
    }
}
