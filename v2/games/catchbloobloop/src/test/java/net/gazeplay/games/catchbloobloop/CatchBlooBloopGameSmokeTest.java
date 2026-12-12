package net.gazeplay.games.catchbloobloop;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import net.gazeplay.games.catchbloobloop.logic.CatchCycle.Phase;
import net.gazeplay.games.catchbloobloop.logic.Moods;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.mascot.Emotion;
import net.gazeplay.sdk.mascot.MascotPreferences;
import net.gazeplay.sdk.mascot.MascotView;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.Locale;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/** Plays Catch BlooBloop for real with a scripted gaze, and checks that nothing leaks afterwards. */
@Tag("fx")
class CatchBlooBloopGameSmokeTest {

    private static final Duration FIXATION = Duration.ofMillis(400);
    private static final Duration CATCH = Duration.ofMillis(900);
    /** Celebration, vanishing, at most 1.5 s hidden, fade-in: with a margin for loaded machines. */
    private static final Duration REAPPEARANCE = Duration.ofSeconds(6);
    private static final Settings FAST = settings(MascotPreferences.DEFAULT);

    private static Settings settings(MascotPreferences mascot) {
        return new Settings(FIXATION, 1, 0, 0, true, BackgroundStyle.DARK, 100, Locale.ENGLISH, true,
            Settings.DEFAULT_PROGRESS_BAR_COLOR, 100, Settings.DEFAULT_QUESTION_LENGTH, true, "", mascot);
    }

    private static boolean isGazeArea(Node node) {
        return node.getStyleClass().contains("mascot-gaze-area");
    }

    private static boolean isHolder(Node node) {
        return node.getStyleClass().contains(BlooBloopHunt.HOLDER_STYLE);
    }

    /** Reads the holder of BlooBloop without keeping it (leak check of the harness). */
    private static <T> T holder(GameHarness harness, Function<Node, T> read) {
        Node node = harness.find(CatchBlooBloopGameSmokeTest::isHolder);
        return FxToolkit.call(() -> read.apply(node));
    }

    private static <T> T mascot(GameHarness harness, Function<MascotView, T> read) {
        Node node = harness.find(candidate -> candidate instanceof MascotView);
        return FxToolkit.call(() -> read.apply((MascotView) node));
    }

    private static Phase phase(GameHarness harness) {
        return holder(harness, node -> (Phase) node.getProperties().get(BlooBloopHunt.PHASE_KEY));
    }

    /** Centre of BlooBloop's gaze area on the screen. */
    private static double[] centre(GameHarness harness) {
        Node area = harness.find(CatchBlooBloopGameSmokeTest::isGazeArea);
        return FxToolkit.call(() -> {
            Bounds bounds = area.localToScreen(area.getBoundsInLocal());
            return new double[] {bounds.getCenterX(), bounds.getCenterY(), bounds.getWidth()};
        });
    }

    private static void waitForPhase(GameHarness harness, Phase expected, Duration timeout) {
        harness.waitUntil(() -> phase(harness) == expected, timeout, "BlooBloop " + expected);
    }

    private static boolean gaugeShown(GameHarness harness) {
        Node gauge = harness.find(node -> node.getStyleClass().contains("catchbloobloop-gauge"));
        return FxToolkit.call(gauge::isVisible);
    }

    @ParameterizedTest
    @EnumSource(CatchBlooBloopVariant.class)
    void aCompleteFixationCatchesHimThenHeReappearsFarAwayWithAnotherCheekyFace(CatchBlooBloopVariant variant) {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, variant, FAST)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            int registrations = harness.gazeRegistrations();
            for (int round = 1; round <= 2; round++) {
                double[] before = centre(harness);
                Emotion face = mascot(harness, MascotView::getEmotion);
                assertThat(face).isIn(Moods.WAITING);

                harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, CATCH);
                assertThat(harness.goalsReached()).isEqualTo(round);
                assertThat(phase(harness)).isIn(Phase.CAUGHT, Phase.LEAVING, Phase.HIDDEN);
                // A real tracker keeps sending samples: the eyes go elsewhere while he vanishes.
                harness.lookAway();

                waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
                double[] after = centre(harness);
                double distance = Math.hypot(after[0] - before[0], after[1] - before[1]);
                assertThat(Math.max(Math.abs(after[0] - before[0]), Math.abs(after[1] - before[1])))
                    .as("the place he was caught at is outside his new box").isGreaterThan(after[2] / 2);
                assertThat(distance).isPositive();
                assertThat(mascot(harness, MascotView::getEmotion)).isIn(Moods.WAITING).isNotEqualTo(face);
                assertThat(harness.gazeRegistrations()).as("nothing accumulates").isEqualTo(registrations);
            }
        }
    }

    @Test
    void aGlanceTooShortCatchesNothingAndLeavesNoNegativeFace() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM, FAST)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            Emotion face = mascot(harness, MascotView::getEmotion);
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(200));
            assertThat(phase(harness)).as("tickled while looked at").isEqualTo(Phase.TICKLED);
            assertThat(mascot(harness, MascotView::getEmotion)).isEqualTo(Moods.TICKLED);
            assertThat(gaugeShown(harness)).isTrue();

            harness.lookAway();
            harness.waitFor(Duration.ofMillis(600));
            assertThat(harness.goalsReached()).isZero();
            assertThat(phase(harness)).isEqualTo(Phase.WAITING);
            assertThat(mascot(harness, MascotView::getEmotion)).isEqualTo(face);
            assertThat(gaugeShown(harness)).isFalse();
        }
    }

    @Test
    void nobodyLookingChangesNothing() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.SMALL, FAST)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            Emotion face = mascot(harness, MascotView::getEmotion);
            harness.lookAway();
            harness.waitFor(Duration.ofMillis(1500));
            assertThat(harness.goalsReached()).isZero();
            assertThat(phase(harness)).isEqualTo(Phase.WAITING);
            assertThat(mascot(harness, MascotView::getEmotion)).isEqualTo(face);
        }
    }

    /**
     * GAZE-COMPAT §2 bis: a gaze resting where BlooBloop reappears never catches him by itself, however long it
     * stays; it must leave him and come back.
     */
    @Test
    void reappearingUnderARestingGazeNeverFiresWithoutALeave() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.LARGE, FAST)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, CATCH);
            assertThat(harness.goalsReached()).isEqualTo(1);

            harness.lookAway();
            // Hidden at his new place: the gaze goes there and rests while he appears, then stays.
            waitForPhase(harness, Phase.HIDDEN, REAPPEARANCE);
            harness.fixatePoint(CatchBlooBloopGameSmokeTest::isGazeArea, 128, 128, Duration.ofMillis(2200));
            assertThat(phase(harness)).isEqualTo(Phase.WAITING);
            harness.fixatePoint(CatchBlooBloopGameSmokeTest::isGazeArea, 128, 128, Duration.ofMillis(1200));
            assertThat(harness.goalsReached()).as("no catch without a leave").isEqualTo(1);
            assertThat(gaugeShown(harness)).as("no gauge for the resting gaze").isFalse();
            assertThat(mascot(harness, MascotView::getEmotion)).isNotEqualTo(Moods.TICKLED);

            harness.lookAway();
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, CATCH);
            assertThat(harness.goalsReached()).as("caught once the gaze left and came back").isEqualTo(2);
        }
    }

    @Test
    void reducedMotionKeepsHimStillButPlayable() {
        Settings still = settings(MascotPreferences.DEFAULT.withReducedMotion(true));
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM, still)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            assertThat(mascot(harness, MascotView::isPlaying)).as("no breathing, no gesture").isFalse();
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(250));
            assertThat(phase(harness)).isEqualTo(Phase.TICKLED);
            assertThat(mascot(harness, MascotView::getEmotion)).as("an expression only").isEqualTo(Moods.TICKLED);
            assertThat(mascot(harness, MascotView::isPlaying)).as("no wriggle").isFalse();
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(500));
            assertThat(harness.goalsReached()).isEqualTo(1);

            // Vanishes by a fade only: never shrinks.
            harness.waitUntil(() -> phase(harness) == Phase.LEAVING || phase(harness) == Phase.HIDDEN,
                REAPPEARANCE, "leaving");
            assertThat(holder(harness, Node::getScaleX)).isEqualTo(1);
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            assertThat(mascot(harness, MascotView::isPlaying)).isFalse();
        }
    }

    @Test
    void heIsShownEvenWhenTheProfileHidesTheMascotElsewhere() {
        Settings without = settings(MascotPreferences.DEFAULT.withEnabled(false));
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.SMALL,
            without)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            assertThat(mascot(harness, MascotView::isVisible)).isTrue();
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, CATCH);
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void theSizePreferenceNeverMakesHimTooBigForTheScreen() {
        Settings huge = settings(MascotPreferences.DEFAULT.withSizePercent(MascotPreferences.MAX_SIZE));
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.LARGE, huge)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            double shortSide = FxToolkit.call(() -> Math.min(harness.context().widthProperty().get(),
                harness.context().heightProperty().get()));
            assertThat(mascot(harness, MascotView::getSize)).isLessThanOrEqualTo(BlooBloopHunt.MAX_RATIO * shortSide);
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, CATCH);
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }
}
