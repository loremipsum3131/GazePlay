package net.gazeplay.games.catchbloobloop;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.paint.Color;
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
import static org.assertj.core.api.Assertions.within;

/** Plays Catch BlooBloop for real with a scripted gaze, and checks that nothing leaks afterwards. */
@Tag("fx")
class CatchBlooBloopGameSmokeTest {

    private static final Duration FIXATION = Duration.ofMillis(400);
    private static final Duration CATCH = Duration.ofMillis(900);
    /** Celebration, vanishing, at most 1.5 s hidden, fade-in: with a margin for loaded machines. */
    private static final Duration REAPPEARANCE = Duration.ofSeconds(6);
    private static final Settings FAST = settings(MascotPreferences.DEFAULT);

    private static Settings settings(MascotPreferences mascot) {
        return settings(true, BackgroundStyle.DARK, mascot);
    }

    private static Settings settings(boolean background, BackgroundStyle style, MascotPreferences mascot) {
        return new Settings(FIXATION, 1, 0, 0, background, style, 100, Locale.ENGLISH, true,
            Settings.DEFAULT_PROGRESS_BAR_COLOR, 100, Settings.DEFAULT_QUESTION_LENGTH, true, "", mascot);
    }

    private static boolean isGazeArea(Node node) {
        return node.getStyleClass().contains(BlooBloopHunt.TARGET_STYLE);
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

    /** Translation and rotation of BlooBloop's node (0 at rest at his place). */
    private static double offset(GameHarness harness) {
        return holder(harness, node -> Math.abs(node.getTranslateX()) + Math.abs(node.getTranslateY())
            + Math.abs(node.getRotate()));
    }

    private static Phase phase(GameHarness harness) {
        return holder(harness, node -> (Phase) node.getProperties().get(BlooBloopHunt.PHASE_KEY));
    }

    /** Centre of BlooBloop's gaze area on the screen. */
    private static double[] centre(GameHarness harness) {
        Node area = harness.find(CatchBlooBloopGameSmokeTest::isGazeArea);
        return FxToolkit.call(() -> {
            Bounds bounds = area.localToScreen(area.getBoundsInLocal());
            return new double[] {bounds.getCenterX(), bounds.getCenterY(), bounds.getWidth(), bounds.getMinX(),
                bounds.getMinY(), bounds.getMaxX(), bounds.getMaxY()};
        });
    }

    /** A gaze resting on the centre of the gaze target where it is now (not following it). */
    private static void restOn(GameHarness harness, Duration duration) {
        Node area = harness.find(CatchBlooBloopGameSmokeTest::isGazeArea);
        double[] centre = FxToolkit.call(() -> {
            Bounds bounds = area.getBoundsInLocal();
            return new double[] {bounds.getCenterX(), bounds.getCenterY()};
        });
        harness.fixatePoint(CatchBlooBloopGameSmokeTest::isGazeArea, centre[0], centre[1], duration);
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
                boolean under = before[0] >= after[3] && before[0] <= after[5] && before[1] >= after[4]
                    && before[1] <= after[6];
                assertThat(under).as("the place he was caught at is outside his new gaze target").isFalse();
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
            restOn(harness, Duration.ofMillis(2200));
            assertThat(phase(harness)).isEqualTo(Phase.WAITING);
            restOn(harness, Duration.ofMillis(1200));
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
            assertThat(mascot(harness, MascotView::getScaleX)).isEqualTo(1);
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

    /** Measures of the backdrop picture, without keeping it (leak check of the harness). */
    private static double[] picture(GameHarness harness) {
        Node node = harness.find(candidate -> candidate.getStyleClass().contains(Scenery.PICTURE_STYLE));
        return FxToolkit.call(() -> {
            javafx.scene.image.ImageView view = (javafx.scene.image.ImageView) node;
            javafx.geometry.Rectangle2D viewport = view.getViewport();
            Bounds bounds = view.getBoundsInParent();
            return new double[] {bounds.getWidth(), bounds.getHeight(),
                harness.context().widthProperty().get(), harness.context().heightProperty().get(),
                viewport.getWidth() / viewport.getHeight(), view.isMouseTransparent() ? 1 : 0,
                view.getParent().getChildrenUnmodifiable().indexOf(view)};
        });
    }

    @ParameterizedTest
    @EnumSource(BackgroundStyle.class)
    void theCartoonBackdropCoversTheAreaBehindEverythingAndNeverTakesTheGaze(BackgroundStyle style) {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM,
            settings(true, style, MascotPreferences.DEFAULT))) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            double[] picture = picture(harness);
            assertThat(picture[0]).isEqualTo(picture[2]);
            assertThat(picture[1]).isEqualTo(picture[3]);
            assertThat(picture[4]).as("never stretched").isCloseTo(picture[2] / picture[3], within(1e-6));
            assertThat(picture[5]).as("transparent to the mouse").isEqualTo(1);
            assertThat(picture[6]).as("behind BlooBloop").isLessThan(2);
            Color expected = style == BackgroundStyle.LIGHT ? Scenery.DAY_SKY : Scenery.NIGHT_SKY;
            Color backdrop = mascot(harness, (MascotView view) -> view.backdropProperty().get());
            assertThat(backdrop).isEqualTo(expected);
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, CATCH);
            assertThat(harness.goalsReached()).isEqualTo(1);
        }
    }

    @Test
    void withoutBackgroundsThePlainColourStays() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM,
            settings(false, BackgroundStyle.DARK, MascotPreferences.DEFAULT))) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            boolean picture = FxToolkit.call(() -> !harness.context().root()
                .lookupAll("." + Scenery.PICTURE_STYLE).isEmpty());
            assertThat(picture).isFalse();
            Color backdrop = mascot(harness, (MascotView view) -> view.backdropProperty().get());
            assertThat(backdrop).isEqualTo(Scenery.DARK_PLAIN);
        }
    }

    /** Catches the waiting BlooBloop, then looks away (a real tracker keeps sending samples). */
    private static void catchOnce(GameHarness harness, int expectedGoals) {
        waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
        harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, CATCH);
        assertThat(harness.goalsReached()).isEqualTo(expectedGoals);
        harness.lookAway();
    }

    /**
     * Every third catch he flies across the screen, lands and wriggles. A gaze following him all along (flight and
     * wriggle) never catches him and sees no gauge; still resting on him once he has landed, it must leave him first.
     */
    @Test
    void everyThirdCatchHeFliesAndWrigglesWithoutBeingCatchable() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM, FAST)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            int registrations = harness.gazeRegistrations();
            for (int round = 1; round <= 2; round++) {
                catchOnce(harness, round);
                waitForPhase(harness, Phase.HIDDEN, REAPPEARANCE); // vanishes: no flight
            }
            catchOnce(harness, 3);
            waitForPhase(harness, Phase.FLYING, REAPPEARANCE);
            boolean moved = false;
            long deadline = System.nanoTime() + Duration.ofSeconds(6).toNanos();
            while (phase(harness) == Phase.FLYING && System.nanoTime() < deadline) {
                moved |= offset(harness) > 0;
                // Follows him: the point looked at is his centre at this moment.
                restOn(harness, Duration.ofMillis(40));
                assertThat(gaugeShown(harness)).as("no gauge while he flies or wriggles").isFalse();
                assertThat(harness.goalsReached()).as("not catchable while he flies or wriggles").isEqualTo(3);
            }
            assertThat(moved).as("he flew").isTrue();
            assertThat(phase(harness)).isEqualTo(Phase.WAITING);
            assertThat(offset(harness))
                .as("landed upright at his place").isZero();
            // The gaze that followed him rests on him: nothing without a leave.
            restOn(harness, Duration.ofSeconds(1));
            assertThat(harness.goalsReached()).isEqualTo(3);
            assertThat(mascot(harness, MascotView::getEmotion)).isIn(Moods.WAITING);
            harness.lookAway();
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, CATCH);
            assertThat(harness.goalsReached()).isEqualTo(4);
            assertThat(harness.gazeRegistrations()).as("nothing accumulates").isEqualTo(registrations);
        }
    }

    /** With reduced motion, the third catch is a normal faded reappearance, amazed: no flight, no wriggle. */
    @Test
    void reducedMotionNeverFlies() {
        Settings still = settings(MascotPreferences.DEFAULT.withReducedMotion(true));
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.SMALL, still)) {
            catchOnce(harness, 1);
            catchOnce(harness, 2);
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            Emotion before = mascot(harness, MascotView::getEmotion);
            catchOnce(harness, 3);
            waitForPhase(harness, Phase.HIDDEN, REAPPEARANCE);
            assertThat(offset(harness))
                .isZero();
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            Emotion after = mascot(harness, MascotView::getEmotion);
            if (before == Emotion.AMAZED) {
                assertThat(after).as("never twice the same face").isNotEqualTo(Emotion.AMAZED);
            } else {
                assertThat(after).isEqualTo(Emotion.AMAZED);
            }
            assertThat(mascot(harness, MascotView::isPlaying)).isFalse();
        }
    }

    private static Settings greeting(Locale locale, boolean enabled) {
        return new Settings(FIXATION, 1, 0, 0, true, BackgroundStyle.DARK, 100, locale, true,
            Settings.DEFAULT_PROGRESS_BAR_COLOR, 100, Settings.DEFAULT_QUESTION_LENGTH, true, "Léo",
            MascotPreferences.DEFAULT.withGreeting(enabled).withGreetingName("Alex"));
    }

    private static String bubbleText(GameHarness harness) {
        Node node = harness.find(candidate -> candidate.getStyleClass().contains("mascot-bubble-text"));
        return FxToolkit.call(() -> ((javafx.scene.control.Label) node).getText());
    }

    @Test
    void aGreetingProfileIsGreetedAtTheFirstAppearanceThenPlays() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM,
            greeting(Locale.ENGLISH, true))) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            assertThat(mascot(harness, MascotView::isSpeaking)).isTrue();
            assertThat(bubbleText(harness)).isEqualTo("Hello Alex!");
            harness.waitUntil(() -> !mascot(harness, MascotView::isSpeaking), Duration.ofSeconds(5),
                "the end of the greeting");
            catchOnce(harness, 1);
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            assertThat(mascot(harness, MascotView::isSpeaking)).as("only at the first appearance").isFalse();
        }
    }

    @Test
    void theGreetingSpeaksThePlayersLanguage() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM,
            greeting(Locale.FRENCH, true))) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            assertThat(bubbleText(harness)).isEqualTo("Bonjour Alex !");
        }
    }

    @Test
    void noGreetingByDefault() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM,
            greeting(Locale.ENGLISH, false))) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            harness.waitFor(Duration.ofMillis(300));
            assertThat(mascot(harness, MascotView::isSpeaking)).isFalse();
        }
    }

    @Test
    void aCatchDuringTheGreetingEndsItAndCounts() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.LARGE,
            greeting(Locale.ENGLISH, true))) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            assertThat(mascot(harness, MascotView::isSpeaking)).isTrue();
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(250));
            assertThat(mascot(harness, MascotView::isSpeaking)).as("tickled: still greeting").isTrue();
            assertThat(phase(harness)).isEqualTo(Phase.TICKLED);
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(500));
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(mascot(harness, MascotView::isSpeaking)).as("bubble removed by the catch").isFalse();
            harness.lookAway();
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
        }
    }

    private static Object hideoutKind(GameHarness harness) {
        return holder(harness, node -> node.getProperties().get(BlooBloopHunt.HIDEOUT_KEY));
    }

    /** Target bounds in the game area, area size, mascot size and lean, without keeping the nodes. */
    private static double[] hideoutMeasures(GameHarness harness) {
        Node area = harness.find(CatchBlooBloopGameSmokeTest::isGazeArea);
        MascotView view = (MascotView) harness.find(candidate -> candidate instanceof MascotView);
        return FxToolkit.call(() -> {
            Bounds target = area.localToScene(area.getBoundsInLocal());
            Bounds root = harness.context().root().localToScene(harness.context().root().getLayoutBounds());
            return new double[] {target.getMinX() - root.getMinX(), target.getMinY() - root.getMinY(),
                target.getWidth(), target.getHeight(), harness.context().widthProperty().get(),
                harness.context().heightProperty().get(), view.getSize(), view.getRotate()};
        });
    }

    /**
     * Now and then he hides at an edge or in a corner: at least 70 % of his box on screen and that part is his gaze
     * target, inside the game area and clear of the Menu corner, leaning inwards with a cheeky face; never twice in a
     * row; caught like anywhere else.
     */
    @Test
    void sometimesHeHidesAtAnEdgeOrInACorner() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM, FAST)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            int registrations = harness.gazeRegistrations();
            int goals = 0;
            for (int round = 0; round < 14 && hideoutKind(harness) == null; round++) {
                catchOnce(harness, ++goals);
                waitForPhase(harness, Phase.WAITING, Duration.ofSeconds(10));
            }
            assertThat(hideoutKind(harness)).as("a hiding place within 14 appearances").isNotNull();
            harness.waitFor(Duration.ofMillis(700)); // out from behind the edge
            double[] measures = hideoutMeasures(harness);
            double side = measures[6];
            assertThat(measures[0]).isGreaterThanOrEqualTo(-0.5);
            assertThat(measures[1]).isGreaterThanOrEqualTo(-0.5);
            assertThat(measures[0] + measures[2]).isLessThanOrEqualTo(measures[4] + 0.5);
            assertThat(measures[1] + measures[3]).isLessThanOrEqualTo(measures[5] + 0.5);
            assertThat(measures[2] * measures[3]).as("at least 70 %% visible")
                .isGreaterThanOrEqualTo(0.7 * side * side - 1);
            assertThat(measures[2] * measures[3]).as("partly hidden").isLessThan(side * side);
            boolean underMenu = measures[0] + measures[2] > measures[4] - BlooBloopHunt.MENU_WIDTH
                && measures[1] < BlooBloopHunt.MENU_HEIGHT;
            assertThat(underMenu).as("never under the Menu button").isFalse();
            assertThat(Math.abs(measures[7])).as("leaning inwards").isGreaterThanOrEqualTo(14);

            catchOnce(harness, ++goals);
            waitForPhase(harness, Phase.WAITING, Duration.ofSeconds(10));
            assertThat(hideoutKind(harness)).as("never twice in a row").isNull();
            assertThat(harness.gazeRegistrations()).isEqualTo(registrations);
        }
    }

    /**
     * During a fixation he shakes, more and more as the gauge fills, while his gaze target never moves: the shake is
     * a movement of the drawing only.
     */
    @Test
    void heShakesMoreAndMoreWhileTheGazeTargetNeverMoves() {
        Settings slow = new Settings(Duration.ofSeconds(2), 1, 0, 0, true, BackgroundStyle.DARK, 100,
            Locale.ENGLISH);
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.LARGE, slow)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            harness.waitFor(Duration.ofMillis(800));
            double[] first = centre(harness);
            double early = 0;
            double late = 0;
            for (int i = 0; i < 12; i++) {
                harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(40));
                double[] now = centre(harness);
                assertThat(now[3]).as("target never moves").isEqualTo(first[3]);
                assertThat(now[4]).isEqualTo(first[4]);
                assertThat(now[5]).isEqualTo(first[5]);
                assertThat(now[6]).isEqualTo(first[6]);
                double shake = mascot(harness,
                    view -> Math.abs(view.getTranslateX()) + Math.abs(view.getTranslateY()));
                if (i < 3) {
                    early = Math.max(early, shake);
                } else if (i >= 8) {
                    late = Math.max(late, shake);
                }
            }
            assertThat(phase(harness)).isEqualTo(Phase.TICKLED);
            assertThat(late).as("shakes").isPositive();
            assertThat(late).as("more and more").isGreaterThan(early);
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(1200));
            assertThat(harness.goalsReached()).isEqualTo(1);
            double rest = mascot(harness, view -> Math.abs(view.getTranslateX()) + Math.abs(view.getTranslateY()));
            assertThat(rest).as("at rest").isZero();
        }
    }

    @Test
    void aFlightLeavesATrailOfGhosts() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.SMALL, FAST)) {
            catchOnce(harness, 1);
            catchOnce(harness, 2);
            catchOnce(harness, 3);
            waitForPhase(harness, Phase.FLYING, REAPPEARANCE);
            boolean trail = false;
            long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
            while (!trail && phase(harness) == Phase.FLYING && System.nanoTime() < deadline) {
                trail = FxToolkit.call(() -> harness.context().root().lookupAll("." + BlooBloopHunt.GHOST_STYLE)
                    .stream().anyMatch(ghost -> ghost.isVisible() && ghost.getOpacity() > 0));
                harness.waitFor(Duration.ofMillis(20));
            }
            assertThat(trail).isTrue();
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            boolean left = FxToolkit.call(() -> harness.context().root().lookupAll("." + BlooBloopHunt.GHOST_STYLE)
                .stream().anyMatch(javafx.scene.Node::isVisible));
            assertThat(left).as("no ghost left after the landing").isFalse();
        }
    }
}
