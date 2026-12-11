package net.gazeplay.sdk.testkit;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.Settings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The harness must catch a game that leaks (regression test of the leak check itself). */
@Tag("fx")
class GameHarnessLeakDetectionTest {

    private static final Settings SETTINGS = new Settings(java.time.Duration.ofMillis(300), 1, 0, 0, false,
        BackgroundStyle.DARK, 100, Locale.ENGLISH);

    /** Timeline started outside the scope: kept alive by the JavaFX timer, it keeps the game context. */
    static volatile Timeline leakedTimeline;

    @GazePlayGame(id = "leaky", category = GameCategory.SELECTION)
    public static final class LeakyGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            Rectangle node = new Rectangle(10, 10);
            context.root().getChildren().add(node);
            leakedTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> node.setX(context.random().nextInt(9))));
            leakedTimeline.setCycleCount(Animation.INDEFINITE);
            leakedTimeline.play();
        }
    }

    @GazePlayGame(id = "clean", category = GameCategory.SELECTION)
    public static final class CleanGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            Rectangle node = new Rectangle(10, 10);
            context.root().getChildren().add(node);
            Timeline timeline = context.scope().animate(
                new Timeline(new KeyFrame(Duration.seconds(1), e -> node.setX(context.random().nextInt(9)))));
            timeline.setCycleCount(Animation.INDEFINITE);
            timeline.play();
            context.scope().listen(context.widthProperty(), (o, a, b) -> node.setY(b.doubleValue() / 2));
            context.gaze().onDwell(node, () -> context.stats().goalReached());
        }
    }

    @AfterEach
    void stopLeak() {
        if (leakedTimeline != null) {
            FxToolkit.run(leakedTimeline::stop);
            leakedTimeline = null;
        }
    }

    @Test
    void detectsAnAnimationOutsideTheScope() {
        GameHarness harness = GameHarness.launch(LeakyGame.class, NoVariant.DEFAULT, SETTINGS);

        assertThatThrownBy(harness::close).isInstanceOf(AssertionError.class).hasMessageContaining("memory leak");
    }

    @Test
    void acceptsAGameThatReleasesEverythingThroughItsScope() {
        GameHarness harness = GameHarness.launch(CleanGame.class, NoVariant.DEFAULT, SETTINGS);

        assertThatCode(harness::close).doesNotThrowAnyException();
    }
}
