package net.gazeplay.sdk.testkit;

import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.ProgressButton;
import net.gazeplay.sdk.Settings;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** The v1 {@code ProgressButton}: gauge shown from the entry, sized from the setting, hidden at exit and on firing. */
@Tag("fx")
class ProgressButtonTest {

    /** Fixation 400 ms, red gauges at 150 % of the v1 size. */
    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, false,
        BackgroundStyle.DARK, 100, Locale.ENGLISH, false, "RED", 150);
    private static final double RADIUS = 40;

    @GazePlayGame(id = "gauge", category = GameCategory.SELECTION)
    public static final class GaugeGame implements Game<NoVariant> {
        @Override
        public void start(GameContext context, NoVariant variant) {
            ProgressButton button = new ProgressButton(context, new Rectangle(200, 200));
            button.disc().setRadius(RADIUS);
            button.node().setId("button");
            button.node().setLayoutX(100);
            button.node().setLayoutY(100);
            context.root().getChildren().add(button.node());
            context.stats().addGoalsToReach(1);
            button.arm(() -> context.stats().goalReached());
        }
    }

    @Test
    void showsTheGaugeFromTheEntryAndFiresAfterTheV1ButtonTiming() {
        try (GameHarness harness = GameHarness.launch(GaugeGame.class, NoVariant.DEFAULT, SETTINGS)) {
            assertThat(gauge(harness, ProgressIndicator::getOpacity)).isZero();
            assertThat(gauge(harness, ProgressIndicator::getMinWidth)).as("v1 init: twice the radius").isEqualTo(2 * RADIUS);
            assertThat(gauge(harness, ProgressIndicator::getStyle)).contains("-fx-progress-color: RED");

            // Within the 300 ms start delay: the gauge already shows, at the size of the setting.
            harness.fixatePoint(ProgressButtonTest::isButton, 100, 100, Duration.ofMillis(150));
            assertThat(gauge(harness, ProgressIndicator::getOpacity)).isEqualTo(ProgressButton.GAUGE_OPACITY);
            assertThat(gauge(harness, ProgressIndicator::getMinWidth)).as("radius x 150 / 50").isEqualTo(RADIUS * 3);
            assertThat(harness.goalsReached()).isZero();

            harness.lookAway();
            assertThat(gauge(harness, ProgressIndicator::getOpacity)).isZero();
            assertThat(harness.goalsReached()).isZero();

            // 300 ms, then the 400 ms fixation.
            harness.fixatePoint(ProgressButtonTest::isButton, 100, 100, Duration.ofSeconds(1));
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(gauge(harness, ProgressIndicator::getOpacity)).as("hidden when it fires").isZero();

            // Once per visit.
            harness.fixatePoint(ProgressButtonTest::isButton, 100, 100, Duration.ofMillis(900));
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void theWholeBoxIsTheTarget() {
        try (GameHarness harness = GameHarness.launch(GaugeGame.class, NoVariant.DEFAULT, SETTINGS)) {
            // A corner of the 200 x 200 content, outside the disc.
            harness.fixatePoint(ProgressButtonTest::isButton, 5, 5, Duration.ofSeconds(1));
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    private static boolean isButton(Node node) {
        return "button".equals(node.getId());
    }

    private static <T> T gauge(GameHarness harness, java.util.function.Function<ProgressIndicator, T> property) {
        Node gauge = harness.find(ProgressIndicator.class::isInstance);
        return FxToolkit.call(() -> property.apply((ProgressIndicator) gauge));
    }
}
