package net.gazeplay.games.opinions;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.ImageView;
import net.gazeplay.games.opinions.logic.OpinionRound;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays Opinions with a simulated gaze for every variant, then checks that nothing leaks. The harness window is
 * 1280 x 800. The display's pointer (a gaze channel, as in v1) is parked outside the window.
 */
@Tag("fx")
class OpinionsGameSmokeTest {

    /** Short fixation: a button fires after 300 ms + 400 ms. */
    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration ANSWER = Duration.ofSeconds(1);
    /** A 5 s fixation: a glance never completes, even on a loaded machine. */
    private static final Settings SLOW = new Settings(Duration.ofSeconds(5), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);

    @ParameterizedTest
    @EnumSource(OpinionsVariant.class)
    void eachButtonOfTheVariantShowsAnotherPictureOncePerVisit(OpinionsVariant variant) {
        List<String> expected = variant == OpinionsVariant.OPINIONS
            ? List.of("thumbup", "thumbdown", "nocare") : List.of("correct2", "error");
        try (GameHarness harness = GameHarness.launch(OpinionsGame.class, variant, FAST)) {
            assertThat(buttonIds(harness)).containsExactlyElementsOf(expected);
            assertThat(pictureLoaded(harness)).isTrue();

            int goals = 0;
            for (String id : expected) {
                String before = pictureUrl(harness);
                // Twice the time needed: a single answer per visit (v1 ProgressButton).
                harness.fixate(node -> id.equals(node.getId()), ANSWER.multipliedBy(2));
                harness.lookAway();
                goals++;
                assertThat(harness.goalsReached()).as("goals after looking at " + id).isEqualTo(goals);
                assertThat(pictureUrl(harness)).as("picture after looking at " + id).isNotEqualTo(before);
            }
        }
    }

    @Test
    void buttonsArePlacedAsInV1() {
        try (GameHarness harness = GameHarness.launch(OpinionsGame.class, OpinionsVariant.ONHB, FAST)) {
            // Yes at the top centre, no at the bottom: x = 1280 / 2 - 1280 / 20, y = 0 and 800 x 16 / 20.
            assertThat(layout(harness, "correct2")).containsExactly(576, 0);
            assertThat(layout(harness, "error")).containsExactly(576, 640);
        }
        try (GameHarness harness = GameHarness.launch(OpinionsGame.class, OpinionsVariant.OPINIONS, FAST)) {
            assertThat(layout(harness, "thumbup")).containsExactly(0, 320);
            assertThat(layout(harness, "thumbdown")).containsExactly(1152, 320);
            assertThat(layout(harness, "nocare")).containsExactly(576, 0);
        }
    }

    @Test
    void aShortGlanceShowsTheGaugeAfterTheButtonDelayButDoesNothing() {
        try (GameHarness harness = GameHarness.launch(OpinionsGame.class, OpinionsVariant.ONGD, SLOW)) {
            String before = pictureUrl(harness);
            // A first sample on the button (the entry), then the clock starts: the button has been looked at for
            // about 60 ms (fixate's last 50 ms wait) more than the measured time.
            harness.fixate(node -> "correct2".equals(node.getId()), Duration.ofMillis(1));
            long start = System.nanoTime();
            harness.fixate(node -> "correct2".equals(node.getId()), Duration.ofMillis(700));
            double progress = gaugeProgress(harness, "correct2");
            double measuredMillis = (System.nanoTime() - start) / 1e6;

            // v1 ProgressButton: the gauge shows from the entry and fills over the fixation length, but only
            // after 300 ms. Filled time: about measured - 240 ms (measured + 60 ms without the delay).
            assertThat(gaugeOpacity(harness, "correct2")).isEqualTo(0.5);
            assertThat(progress).isPositive();
            assertThat(progress * SLOW.fixationLength().toMillis())
                .as("filled time (ms) after %.0f ms measured on the button", measuredMillis)
                .isLessThanOrEqualTo(measuredMillis - 150);
            harness.lookAway();

            assertThat(gaugeOpacity(harness, "correct2")).isZero();
            assertThat(gaugeProgress(harness, "correct2")).isZero();
            assertThat(harness.goalsReached()).isZero();
            assertThat(pictureUrl(harness)).isEqualTo(before);
        }
    }

    @Test
    void tenPicturesEndTheRoundWithTheWinTransition() {
        try (GameHarness harness = GameHarness.launch(OpinionsGame.class, OpinionsVariant.ONDG, FAST)) {
            int answers = 0;
            // Each answer counts at least one draw: at most ten answers.
            while (buttonIds(harness).size() == 2) {
                assertThat(answers).isLessThan(OpinionRound.PICTURES_PER_ROUND);
                String id = answers % 2 == 0 ? "correct2" : "error";
                harness.fixate(node -> id.equals(node.getId()), ANSWER);
                harness.lookAway();
                answers++;
                assertThat(harness.goalsReached()).isEqualTo(answers);
            }
            assertThat(harness.ended()).isFalse();
            // Win transition (about 7 s), then the end of the round.
            harness.waitUntil(harness::ended, Duration.ofSeconds(20), "the end of the round");
        }
    }

    private static boolean isButton(Node node) {
        return node.getStyleClass().contains(OpinionsBoard.BUTTON_STYLE);
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    private static List<String> buttonIds(GameHarness harness) {
        return FxToolkit.call(() -> {
            List<String> ids = new ArrayList<>();
            collect(harness.context().root(), OpinionsGameSmokeTest::isButton, ids);
            return ids;
        });
    }

    private static void collect(Node node, Predicate<Node> filter, List<String> ids) {
        if (filter.test(node)) {
            ids.add(node.getId());
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collect(child, filter, ids);
            }
        }
    }

    private static int[] layout(GameHarness harness, String id) {
        return FxToolkit.call(() -> {
            Node button = harness.context().root().lookup("#" + id);
            return new int[] {(int) Math.round(button.getLayoutX()), (int) Math.round(button.getLayoutY())};
        });
    }

    private static double gaugeOpacity(GameHarness harness, String id) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id)
            .lookup("." + OpinionsBoard.GAUGE_STYLE).getOpacity());
    }

    private static double gaugeProgress(GameHarness harness, String id) {
        return FxToolkit.call(() -> ((javafx.scene.control.ProgressIndicator) harness.context().root()
            .lookup("#" + id).lookup("." + OpinionsBoard.GAUGE_STYLE)).getProgress());
    }

    private static String pictureUrl(GameHarness harness) {
        return FxToolkit.call(() -> ((ImageView) harness.context().root().lookup("." + OpinionsBoard.PICTURE_STYLE))
            .getImage().getUrl());
    }

    private static boolean pictureLoaded(GameHarness harness) {
        return FxToolkit.call(() -> harness.context().root().lookup("." + OpinionsBoard.PICTURE_STYLE)
            instanceof ImageView view && view.getImage() != null && !view.getImage().isError()
            && view.getImage().getUrl() != null);
    }
}
