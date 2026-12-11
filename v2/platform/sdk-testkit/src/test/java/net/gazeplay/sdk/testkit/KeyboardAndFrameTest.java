package net.gazeplay.sdk.testkit;

import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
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
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/** {@code keyboard()} and {@code scope().everyFrame}: delivered while the game runs, released when it ends. */
@Tag("fx")
class KeyboardAndFrameTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(300), 1, 0, 0, false,
        BackgroundStyle.DARK, 100, Locale.ENGLISH);
    static final List<String> KEYS = new CopyOnWriteArrayList<>();
    static final AtomicLong FRAMES = new AtomicLong();
    static final AtomicLong LAST_FRAME = new AtomicLong();

    @GazePlayGame(id = "keys", category = GameCategory.ACTION_REACTION)
    public static final class KeysGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            context.keyboard().onKey(KeyCode.SPACE, pressed -> KEYS.add("SPACE " + pressed));
            context.keyboard().onKey(KeyCode.Q, pressed -> KEYS.add("Q " + pressed));
            context.keyboard().onKey(KeyCode.ENTER, pressed -> KEYS.add("ENTER " + pressed)).close();
            context.scope().everyFrame(now -> {
                FRAMES.incrementAndGet();
                LAST_FRAME.set(now);
            });
        }
    }

    @Test
    void deliversKeysButTheQuitKeyAndCallsEveryFrameUntilTheGameEnds() {
        KEYS.clear();
        FRAMES.set(0);
        Scene[] scene = new Scene[1];
        try (GameHarness harness = GameHarness.launch(KeysGame.class, NoVariant.DEFAULT, SETTINGS)) {
            FxToolkit.run(() -> ((GameSession) harness.context()).setQuitKey(KeyCode.Q));
            scene[0] = FxToolkit.call(() -> harness.context().root().getScene());
            press(scene[0], KeyCode.SPACE);
            press(scene[0], KeyCode.Q);
            press(scene[0], KeyCode.ENTER);
            assertThat(KEYS).containsExactly("SPACE true", "SPACE false");

            harness.waitUntil(() -> FRAMES.get() > 3, Duration.ofSeconds(5), "frames");
            assertThat(LAST_FRAME.get()).isPositive();
        }
        long frames = FRAMES.get();
        press(scene[0], KeyCode.SPACE);
        assertThat(KEYS).as("released with the game").hasSize(2);
        FxToolkit.run(() -> { });
        try {
            Thread.sleep(200);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        assertThat(FRAMES.get()).as("timer stopped with the game").isLessThanOrEqualTo(frames + 1);
    }

    @Test
    void followsTheGameAreaToAnotherScene() {
        KEYS.clear();
        try (GameHarness harness = GameHarness.launch(KeysGame.class, NoVariant.DEFAULT, SETTINGS)) {
            Scene[] scenes = FxToolkit.call(() -> {
                Pane area = harness.context().root();
                Scene first = area.getScene();
                first.setRoot(new Pane());
                return new Scene[] {first, new Scene(new Pane(area))};
            });
            press(scenes[0], KeyCode.SPACE);
            assertThat(KEYS).as("left scene").isEmpty();
            press(scenes[1], KeyCode.SPACE);
            assertThat(KEYS).containsExactly("SPACE true", "SPACE false");
        }
    }

    private static void press(Scene scene, KeyCode key) {
        FxToolkit.run(() -> {
            Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false));
            Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_RELEASED, "", "", key, false, false, false, false));
        });
    }
}
