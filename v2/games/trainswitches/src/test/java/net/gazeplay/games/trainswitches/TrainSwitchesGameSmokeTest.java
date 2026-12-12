package net.gazeplay.games.trainswitches;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.shape.QuadCurve;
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
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays the networks in a 1280 x 800 window: a switch changes position under the gaze; a single train leaves after
 * the countdown and reaches a station (score, stopwatch); in the pause variant, the game stops when the train reaches
 * the first switch and goes on when the player looks at the resume button or the caregiver clicks it.
 */
@Tag("fx")
class TrainSwitchesGameSmokeTest {

    private static final Settings SETTINGS = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK,
        100, Locale.ENGLISH);
    /** Countdown 5 s, then 5 / 0.75 s to the first switch and 2 / 0.75 s to the yellow station, plus margin. */
    private static final Duration ONE_TRAIN = Duration.ofSeconds(30);
    private static final GameHarness.Options ONE = GameHarness.Options.DEFAULT.withVariantNumber(1);

    @ParameterizedTest
    @EnumSource(TrainSwitchesVariant.class)
    void lookingAtASwitchChangesItsPosition(TrainSwitchesVariant variant) {
        try (GameHarness harness = GameHarness.launch(TrainSwitchesGame.class, variant, SETTINGS, ONE)) {
            assertThat(count(harness, TrainSwitchesGameSmokeTest::isSwitch)).isEqualTo(switchesOf(variant));
            double before = curveEnd(harness);
            harness.fixate(TrainSwitchesGameSmokeTest::isSwitch, Duration.ofSeconds(1));
            harness.waitUntil(() -> curveEnd(harness) != before, Duration.ofSeconds(5), "the switch to change");
            harness.lookAway();
            // Once per visit: still on the other position after a second look shorter than the fixation.
            double changed = curveEnd(harness);
            harness.fixate(TrainSwitchesGameSmokeTest::isSwitch, Duration.ofMillis(200));
            harness.lookAway();
            assertThat(curveEnd(harness)).isEqualTo(changed);
        }
    }

    @Test
    void aTrainLeavesTheCaveAndReachesAStation() {
        try (GameHarness harness = GameHarness.launch(TrainSwitchesGame.class, TrainSwitchesVariant.STATIONS_3_CLASSIC,
            SETTINGS, ONE)) {
            assertThat(text(harness, TrainSwitchesGame.SCORE_STYLE)).isEmpty();
            harness.waitUntil(() -> count(harness, n -> n.getStyleClass().contains(TrainSwitchesGame.TRAIN_STYLE)) == 1,
                Duration.ofSeconds(10), "a train to leave");
            harness.waitUntil(() -> !text(harness, TrainSwitchesGame.SCORE_STYLE).isEmpty(), ONE_TRAIN,
                "the train to reach a station");
            assertThat(text(harness, TrainSwitchesGame.SCORE_STYLE)).matches("Score: [01]/1");
            assertThat(goalsToReach(harness)).isEqualTo(1);
            assertThat(text(harness, TrainSwitchesGame.STOPWATCH_STYLE)).matches("0:\\d\\d");
            assertThat(count(harness, n -> n.getStyleClass().contains(TrainSwitchesGame.TRAIN_STYLE))).isZero();
        }
    }

    @Test
    void thePauseVariantWaitsForTheGazeOnTheResumeButton() {
        try (GameHarness harness = GameHarness.launch(TrainSwitchesGame.class, TrainSwitchesVariant.STATIONS_3_PAUSE,
            SETTINGS, ONE)) {
            // Outside a pause, the hidden button does not react (v1: the eye tracker started its gauge and could
            // trigger it): no gauge while the gaze stays on it.
            harness.fixate(TrainSwitchesGameSmokeTest::isResume, Duration.ofMillis(300));
            assertThat(gaugeOpacity(harness)).isZero();
            harness.lookAway();
            assertThat(resumeShown(harness)).isFalse();

            harness.waitUntil(() -> resumeShown(harness), ONE_TRAIN, "the game to pause at the first switch");
            // Paused: the train would reach its station in less than 3 s.
            harness.waitFor(Duration.ofSeconds(4));
            assertThat(text(harness, TrainSwitchesGame.SCORE_STYLE)).isEmpty();

            harness.fixate(TrainSwitchesGameSmokeTest::isResume, Duration.ofMillis(300));
            assertThat(gaugeOpacity(harness)).isEqualTo(1);
            harness.fixate(TrainSwitchesGameSmokeTest::isResume, Duration.ofSeconds(1));
            harness.lookAway();
            assertThat(resumeShown(harness)).isFalse();
            harness.waitUntil(() -> !text(harness, TrainSwitchesGame.SCORE_STYLE).isEmpty(), ONE_TRAIN,
                "the train to reach a station");
        }
    }

    @Test
    void theCaregiverCanResumeWithAClick() {
        try (GameHarness harness = GameHarness.launch(TrainSwitchesGame.class, TrainSwitchesVariant.STATIONS_3_PAUSE,
            SETTINGS, ONE)) {
            harness.waitUntil(() -> resumeShown(harness), ONE_TRAIN, "the game to pause at the first switch");
            harness.click(TrainSwitchesGameSmokeTest::isResume);
            assertThat(resumeShown(harness)).isFalse();
            harness.waitUntil(() -> !text(harness, TrainSwitchesGame.SCORE_STYLE).isEmpty(), ONE_TRAIN,
                "the train to reach a station");
        }
    }

    private static boolean isSwitch(Node node) {
        return node.getStyleClass().contains(TrainSwitchesGame.SWITCH_STYLE);
    }

    private static boolean isResume(Node node) {
        return node.getStyleClass().contains(TrainSwitchesGame.RESUME_STYLE);
    }

    private static int switchesOf(TrainSwitchesVariant variant) {
        return switch (variant.stations()) {
            case 3 -> 2;
            case 8 -> 7;
            default -> 12;
        };
    }

    private static double curveEnd(GameHarness harness) {
        return FxToolkit.call(() -> {
            Group group = (Group) first(harness.context().root(), TrainSwitchesGameSmokeTest::isSwitch);
            QuadCurve curve = (QuadCurve) group.getChildren().get(1);
            return curve.getEndX() * 10_000 + curve.getEndY();
        });
    }

    private static boolean resumeShown(GameHarness harness) {
        return FxToolkit.call(() -> {
            Button button = (Button) first(harness.context().root(), TrainSwitchesGameSmokeTest::isResume);
            return button.isVisible() && !button.isDisabled();
        });
    }

    private static double gaugeOpacity(GameHarness harness) {
        return FxToolkit.call(() -> first(harness.context().root(),
            n -> n.getStyleClass().contains(TrainSwitchesGame.GAUGE_STYLE)).getOpacity());
    }

    private static String text(GameHarness harness, String style) {
        return FxToolkit.call(() -> ((Label) first(harness.context().root(), n -> n.getStyleClass().contains(style))).getText());
    }

    private static int goalsToReach(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().stats().goalsToReach());
    }

    private static int count(GameHarness harness, Predicate<Node> filter) {
        return FxToolkit.call(() -> count(harness.context().root(), filter));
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

    private static int count(Node node, Predicate<Node> filter) {
        int found = filter.test(node) ? 1 : 0;
        if (node instanceof javafx.scene.Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found += count(child, filter);
            }
        }
        return found;
    }
}
