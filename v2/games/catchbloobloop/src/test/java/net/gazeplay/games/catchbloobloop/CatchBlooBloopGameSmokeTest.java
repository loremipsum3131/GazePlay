package net.gazeplay.games.catchbloobloop;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import net.gazeplay.games.catchbloobloop.logic.CatchCycle.Phase;
import net.gazeplay.gaze.GazeEventType;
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
import java.util.List;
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

    /**
     * Settings of the gaze tests: plain backdrop (the drawings are tested by their own tests; drawn in software by the
     * test display, under load, they would only slow the frames that the fixations are timed on).
     */
    private static Settings settings(MascotPreferences mascot) {
        return settings(false, BackgroundStyle.DARK, mascot);
    }

    private static Settings settings(boolean background, BackgroundStyle style, MascotPreferences mascot) {
        return new Settings(FIXATION, 1, 0, 0, background, style, 100, Locale.ENGLISH, true,
            Settings.DEFAULT_PROGRESS_BAR_COLOR, 100, Settings.DEFAULT_QUESTION_LENGTH, true, "", mascot);
    }

    /** Plain backdrop and a long fixation: a fixation stays in progress however slow the test machine is. */
    private static Settings slowFixation(MascotPreferences mascot) {
        return new Settings(SLOW_FIXATION, 1, 0, 0, false, BackgroundStyle.DARK, 100, Locale.ENGLISH, true,
            Settings.DEFAULT_PROGRESS_BAR_COLOR, 100, Settings.DEFAULT_QUESTION_LENGTH, true, "", mascot);
    }

    private static final Duration SLOW_FIXATION = Duration.ofMillis(1500);
    private static final Duration SLOW_CATCH = Duration.ofMillis(2200);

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
        Settings still = slowFixation(MascotPreferences.DEFAULT.withReducedMotion(true));
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM, still)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            assertThat(mascot(harness, MascotView::isPlaying)).as("no breathing, no gesture").isFalse();
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(200));
            assertThat(phase(harness)).isEqualTo(Phase.TICKLED);
            assertThat(mascot(harness, MascotView::getEmotion)).as("an expression only").isEqualTo(Moods.TICKLED);
            assertThat(mascot(harness, MascotView::isPlaying)).as("no wriggle").isFalse();
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, SLOW_CATCH);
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

    /** Every measure of {@link #drawnVersusBoxes}, written to {@code $MEASURES_FILE} when set (reports). */
    private static final List<String> MEASURES = new java.util.concurrent.CopyOnWriteArrayList<>();

    @org.junit.jupiter.api.AfterAll
    static void writeMeasures() throws java.io.IOException {
        String file = System.getenv("MEASURES_FILE");
        if (file != null && !MEASURES.isEmpty()) {
            java.nio.file.Files.write(java.nio.file.Path.of(file), MEASURES);
        }
    }

    /** The bounds really drawn by a foreground element in the game area, its glow included (FX thread). */
    private static Bounds elementBox(Node element) {
        return element.localToScene(element.getBoundsInLocal());
    }

    /** The bounds drawn by {@code element} without its glows (effects set aside for the measure; FX thread). */
    private static Bounds opaqueBounds(Node element) {
        java.util.Map<Node, javafx.scene.effect.Effect> effects = new java.util.HashMap<>();
        collectEffects(element, effects);
        effects.keySet().forEach(node -> node.setEffect(null));
        Bounds bounds = element.localToScene(element.getBoundsInLocal());
        effects.forEach(Node::setEffect);
        return bounds;
    }

    private static void collectEffects(Node node, java.util.Map<Node, javafx.scene.effect.Effect> effects) {
        if (node.getEffect() != null) {
            effects.put(node, node.getEffect());
        }
        if (node instanceof javafx.scene.Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> collectEffects(child, effects));
        }
    }

    /**
     * For each foreground element: the bounds it really draws without its glow, compared with its opaque box (the
     * box the game reasons with), and with its glow, compared with the space it covers.
     */
    private static List<String> drawnVersusBoxes(GameHarness harness) {
        return FxToolkit.call(() -> {
            List<String> wrong = new java.util.ArrayList<>();
            for (Node element : harness.context().root().lookupAll("." + Scenery.FOREGROUND_STYLE)) {
                net.gazeplay.games.catchbloobloop.logic.Hideouts.Box box =
                    (net.gazeplay.games.catchbloobloop.logic.Hideouts.Box) element.getProperties().get(Scenery.BOX_KEY);
                net.gazeplay.games.catchbloobloop.logic.Hideouts.Box cover =
                    (net.gazeplay.games.catchbloobloop.logic.Hideouts.Box) element.getProperties().get(
                        Scenery.COVER_KEY);
                Bounds opaque = opaqueBounds(element);
                Bounds drawn = elementBox(element);
                String measured = String.format(Locale.ROOT, "%s opaque %.1f,%.1f..%.1f,%.1f box %.1f,%.1f..%.1f,%.1f"
                        + " drawn %.1f,%.1f..%.1f cover %.1f,%.1f..%.1f", element.getStyleClass(), opaque.getMinX(),
                    opaque.getMinY(), opaque.getMaxX(), opaque.getMaxY(), box.x(), box.y(), box.x() + box.width(),
                    box.y() + box.height(), drawn.getMinX(), drawn.getMinY(), drawn.getMaxX(), cover.x(), cover.y(),
                    cover.x() + cover.width());
                boolean exact = Math.abs(opaque.getMinX() - box.x()) <= 2 && Math.abs(opaque.getMinY() - box.y()) <= 2
                    && Math.abs(opaque.getMaxX() - box.x() - box.width()) <= 2
                    && Math.abs(opaque.getMaxY() - box.y() - box.height()) <= 2;
                boolean covered = drawn.getMinX() >= cover.x() - 2 && drawn.getMinY() >= cover.y() - 2
                    && drawn.getMaxX() <= cover.x() + cover.width() + 2;
                if (!exact || !covered) {
                    wrong.add(measured);
                }
                MEASURES.add(measured);
            }
            return wrong;
        });
    }

    /**
     * Each foreground element is drawn exactly in its opaque box (to 2 pixels, glow aside), and its glow stays in
     * the space it covers, by day and at night, at two sizes of the area.
     */
    @ParameterizedTest
    @EnumSource(BackgroundStyle.class)
    void theElementsAreDrawnExactlyInTheirBoxes(BackgroundStyle style) {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM,
            settings(true, style, MascotPreferences.DEFAULT))) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            assertThat(drawnVersusBoxes(harness)).as("1280 x 800").isEmpty();
            resize(harness, 1024, 768);
            harness.waitFor(Duration.ofMillis(300));
            assertThat(drawnVersusBoxes(harness)).as("1024 x 768").isEmpty();
        }
    }

    /** Measures of the backdrop picture, without keeping it (leak check of the harness). */
    private static double[] picture(GameHarness harness) {
        Node node = harness.find(candidate -> candidate.getStyleClass().contains(Scenery.PICTURE_STYLE));
        return FxToolkit.call(() -> {
            javafx.scene.Parent picture = (javafx.scene.Parent) node;
            Node art = picture.getChildrenUnmodifiable().getFirst();
            Bounds drawn = art.getBoundsInParent();
            Bounds clip = picture.getClip().getBoundsInLocal();
            javafx.scene.transform.Scale scale = (javafx.scene.transform.Scale) art.getTransforms().getFirst();
            double width = harness.context().widthProperty().get();
            double height = harness.context().heightProperty().get();
            boolean covers = drawn.getMinX() <= 0.5 && drawn.getMinY() <= 0.5 && drawn.getMaxX() >= width - 0.5
                && drawn.getMaxY() >= height - 0.5;
            boolean raster = !picture.lookupAll("ImageView").isEmpty();
            return new double[] {clip.getWidth(), clip.getHeight(), width, height,
                scale.getX() / scale.getY(), picture.isMouseTransparent() ? 1 : 0,
                node.getParent().getChildrenUnmodifiable().indexOf(node), covers ? 1 : 0, raster ? 1 : 0};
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
            assertThat(picture[4]).as("never stretched").isCloseTo(1, within(1e-9));
            assertThat(picture[7]).as("covers the whole area").isEqualTo(1);
            assertThat(picture[8]).as("vector shapes only, no raster image").isZero();
            assertThat(picture[5]).as("transparent to the mouse").isEqualTo(1);
            assertThat(picture[6]).as("behind BlooBloop").isLessThan(2);
            List<Color> expected = style == BackgroundStyle.LIGHT ? List.of(Scenery.DAY_SKY, Scenery.DAY_GRASS)
                : List.of(Scenery.NIGHT_SKY, Scenery.NIGHT_GRASS);
            Color backdrop = mascot(harness, (MascotView view) -> view.backdropProperty().get());
            assertThat(backdrop).isIn(expected);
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
        catchOnce(harness, expectedGoals, CATCH);
    }

    private static void catchOnce(GameHarness harness, int expectedGoals, Duration fixation) {
        waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
        harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, fixation);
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
        return new Settings(FIXATION, 1, 0, 0, false, BackgroundStyle.DARK, 100, locale, true,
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
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(120));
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
            holder(harness, node -> node.getProperties().put(BlooBloopHunt.FORCE_EDGE_KEY, true));
            catchOnce(harness, ++goals);
            waitForPhase(harness, Phase.WAITING, Duration.ofSeconds(10));
            Object kind = hideoutKind(harness);
            assertThat(kind).isInstanceOf(net.gazeplay.games.catchbloobloop.logic.Hideouts.Kind.class);
            assertThat(((net.gazeplay.games.catchbloobloop.logic.Hideouts.Kind) kind).behind()).isFalse();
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
            assertThat(harness.gazeRegistrations()).isEqualTo(registrations);
        }
    }

    /**
     * During a fixation he shakes, more and more as the gauge fills, while his gaze target never moves: the shake is
     * a movement of the drawing only.
     */
    @Test
    void heShakesMoreAndMoreWhileTheGazeTargetNeverMoves() {
        Settings slow = new Settings(Duration.ofSeconds(2), 1, 0, 0, false, BackgroundStyle.DARK, 100,
            Locale.ENGLISH);
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.LARGE, slow)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            harness.waitFor(Duration.ofMillis(800));
            double[] first = centre(harness);
            double early = 0;
            double late = 0;
            long start = System.nanoTime();
            // Sampled for 1.5 s of the 2 s fixation, whatever the speed of the machine.
            for (double elapsed = 0; elapsed < 1.5; elapsed = (System.nanoTime() - start) / 1e9) {
                harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(40));
                double[] now = centre(harness);
                assertThat(now[3]).as("target never moves").isEqualTo(first[3]);
                assertThat(now[4]).isEqualTo(first[4]);
                assertThat(now[5]).isEqualTo(first[5]);
                assertThat(now[6]).isEqualTo(first[6]);
                double shake = mascot(harness,
                    view -> Math.abs(view.getTranslateX()) + Math.abs(view.getTranslateY()));
                if (elapsed < 0.4) {
                    early = Math.max(early, shake);
                } else if (elapsed > 1.0) {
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

    /** Resizes the window (and the game area with it). */
    private static void resize(GameHarness harness, double width, double height) {
        FxToolkit.run(() -> {
            javafx.stage.Window window = harness.context().root().getScene().getWindow();
            window.setWidth(width);
            window.setHeight(height);
        });
        harness.waitUntil(() -> FxToolkit.call(() -> harness.context().widthProperty().get() <= width + 1
            && harness.context().heightProperty().get() <= height + 1), Duration.ofSeconds(3), "the resize");
    }

    /** Centre of the gaze target in the game area. */
    private static double[] relativeCentre(GameHarness harness) {
        Node area = harness.find(CatchBlooBloopGameSmokeTest::isGazeArea);
        return FxToolkit.call(() -> {
            Bounds target = area.localToScene(area.getBoundsInLocal());
            return new double[] {target.getCenterX(), target.getCenterY()};
        });
    }

    /** Whether the gaze target lies inside the game area. */
    private static boolean targetInside(GameHarness harness) {
        Node area = harness.find(CatchBlooBloopGameSmokeTest::isGazeArea);
        return FxToolkit.call(() -> {
            Bounds target = area.localToScene(area.getBoundsInLocal());
            return target.getMinX() >= -0.5 && target.getMinY() >= -0.5
                && target.getMaxX() <= harness.context().widthProperty().get() + 0.5
                && target.getMaxY() <= harness.context().heightProperty().get() + 0.5;
        });
    }

    /**
     * A smaller game area (window resized) cutting his gaze target: he is put back inside it, catchable again, never
     * moved during a fixation in progress.
     */
    @Test
    void aSmallerAreaPutsHimBackInsideButNeverDuringAFixation() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM,
            slowFixation(MascotPreferences.DEFAULT))) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            int goals = 0;
            double[] centre = relativeCentre(harness);
            // A place on the right or at the bottom, so that a smaller area cuts the target.
            for (int round = 0; round < 8 && centre[0] <= 700 && centre[1] <= 450; round++) {
                catchOnce(harness, ++goals, SLOW_CATCH);
                waitForPhase(harness, Phase.WAITING, Duration.ofSeconds(10));
                centre = relativeCentre(harness);
            }
            harness.waitFor(Duration.ofMillis(600));
            double[] before = centre(harness);
            double width = centre[0] > 700 ? centre[0] : 1280;
            double height = centre[0] > 700 ? 800 : centre[1];
            // During a fixation: the target stays where it is.
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, Duration.ofMillis(150));
            assertThat(phase(harness)).isEqualTo(Phase.TICKLED);
            resize(harness, width, height);
            double[] during = centre(harness);
            assertThat(during[3]).as("never moved during a fixation").isEqualTo(before[3]);
            assertThat(during[4]).isEqualTo(before[4]);
            harness.lookAway();
            harness.waitUntil(() -> targetInside(harness), Duration.ofSeconds(3), "him back inside the area");
            assertThat(phase(harness)).isEqualTo(Phase.WAITING);
            harness.waitFor(Duration.ofMillis(500)); // settled
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, SLOW_CATCH);
            assertThat(harness.goalsReached()).as("catchable again").isEqualTo(goals + 1);
        }
    }

    /**
     * A pointer resting where he first appears (JavaFX reports its hover late, after the appearance) never catches
     * him; a real move of the pointer does. Simulated pointer events on the target: the real pointer is checked by
     * {@code CatchBlooBloopPointerTest} (fxPointerTest).
     */
    @Test
    void aPointerRestingWhereHeFirstAppearsNeverCatchesHimByItself() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.LARGE, FAST)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            harness.waitFor(Duration.ofMillis(300));
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.ENTERED, 100, 100);
            harness.waitFor(Duration.ofMillis(900));
            assertThat(harness.goalsReached()).isZero();
            assertThat(gaugeShown(harness)).isFalse();
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.MOVED, 100, 100);
            harness.waitFor(Duration.ofMillis(500));
            assertThat(harness.goalsReached()).as("an event repeated at the same place is no move").isZero();
            // The pointer really moves: it leaves him and comes back.
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.EXITED, -20, 100);
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.ENTERED, 40, 100);
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.MOVED, 60, 110);
            harness.waitUntil(() -> harness.goalsReached() == 1, Duration.ofSeconds(2), "the catch by the pointer");
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.EXITED, -20, 100);
        }
    }

    @Test
    void aPointerArrivingAndMovingOnHimAtTheFirstAppearanceCatchesHim() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.LARGE, FAST)) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.ENTERED, 20, 100);
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.MOVED, 60, 104);
            harness.waitUntil(() -> harness.goalsReached() == 1, Duration.ofSeconds(2), "the catch by the pointer");
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.EXITED, -20, 100);
        }
    }

    /**
     * Measures of a hiding place behind an element: target bounds, side of the box, overlap of the box with an
     * element, overlap of the target with an element, z-order of the layers, without keeping the nodes.
     */
    private static double[] behindMeasures(GameHarness harness) {
        Node area = harness.find(CatchBlooBloopGameSmokeTest::isGazeArea);
        MascotView view = (MascotView) harness.find(candidate -> candidate instanceof MascotView);
        return FxToolkit.call(() -> {
            javafx.scene.layout.Pane root = harness.context().root();
            Bounds target = root.sceneToLocal(area.localToScene(area.getBoundsInLocal()));
            javafx.geometry.BoundingBox box = new javafx.geometry.BoundingBox(view.getParent().getLayoutX(),
                view.getParent().getLayoutY(), view.getSize(), view.getSize());
            List<Node> elements = List.copyOf(root.lookupAll("." + Scenery.FOREGROUND_STYLE));
            boolean boxBehind = elements.stream().anyMatch(element -> opaqueBounds(element).intersects(box));
            // JavaFX bounds that only touch intersect: half a pixel inside the target.
            javafx.geometry.BoundingBox inner = new javafx.geometry.BoundingBox(target.getMinX() + 0.5,
                target.getMinY() + 0.5, target.getWidth() - 1, target.getHeight() - 1);
            boolean targetUnder = elements.stream().anyMatch(element -> elementBox(element).intersects(inner));
            boolean transparent = elements.stream().allMatch(Node::isMouseTransparent);
            Node gauge = root.lookup(".catchbloobloop-gauge");
            Node picture = root.lookup("." + Scenery.PICTURE_STYLE);
            Node foreground = elements.getFirst().getParent();
            List<Node> layers = root.getChildrenUnmodifiable();
            boolean ordered = layers.indexOf(picture) < layers.indexOf(view.getParent())
                && layers.indexOf(view.getParent()) < layers.indexOf(foreground)
                && layers.indexOf(foreground) < layers.indexOf(gauge);
            return new double[] {target.getWidth(), target.getHeight(), view.getSize(), boxBehind ? 1 : 0,
                targetUnder ? 1 : 0, transparent ? 1 : 0, ordered ? 1 : 0, elements.size(), target.getMinX(),
                target.getMinY(), target.getMaxX(), target.getMaxY(), root.getWidth(), root.getHeight()};
        });
    }

    /**
     * In depth: backdrop below BlooBloop, foreground elements above him (transparent to the mouse, never targets),
     * gauge above them. Behind an element, at least 70 % of him is seen and his gaze target is the part seen.
     */
    @ParameterizedTest
    @EnumSource(BackgroundStyle.class)
    void heHidesBehindAForegroundElementAndOnlyThePartSeenIsHisTarget(BackgroundStyle style) {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM,
            settings(true, style, MascotPreferences.DEFAULT))) {
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            int registrations = harness.gazeRegistrations();
            holder(harness, node -> node.getProperties().put(BlooBloopHunt.FORCE_BEHIND_KEY, true));
            catchOnce(harness, 1);
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            Object kind = hideoutKind(harness);
            assertThat(kind).isInstanceOf(net.gazeplay.games.catchbloobloop.logic.Hideouts.Kind.class);
            assertThat(((net.gazeplay.games.catchbloobloop.logic.Hideouts.Kind) kind).behind()).isTrue();
            harness.waitFor(Duration.ofMillis(700));
            double[] m = behindMeasures(harness);
            double side = m[2];
            assertThat(m[7]).as("three foreground elements").isEqualTo(3);
            assertThat(m[6]).as("backdrop < BlooBloop < foreground < gauge").isEqualTo(1);
            assertThat(m[5]).as("elements transparent to the mouse").isEqualTo(1);
            assertThat(m[3]).as("partly behind an element").isEqualTo(1);
            assertThat(m[4]).as("his target is never under an element").isZero();
            assertThat(m[0] * m[1]).as("at least 70 %% seen").isGreaterThanOrEqualTo(0.7 * side * side - 1);
            assertThat(Math.min(m[0], m[1])).isGreaterThanOrEqualTo(100);
            assertThat(m[8]).isGreaterThanOrEqualTo(-0.5);
            assertThat(m[9]).isGreaterThanOrEqualTo(-0.5);
            assertThat(m[10]).isLessThanOrEqualTo(m[12] + 0.5);
            assertThat(m[11]).isLessThanOrEqualTo(m[13] + 0.5);
            assertThat(harness.gazeRegistrations()).as("elements are never gaze targets").isEqualTo(registrations);
            catchOnce(harness, 2);
        }
    }

    @Test
    void theBackdropsAreDrawnNotPictures() {
        // Vector drawings only: no image left in the game's resources but its thumbnail.
        for (String name : List.of("day.jpg", "night.jpg", "day-bush.png", "night-rock.png")) {
            assertThat(CatchBlooBloopGame.class.getResource("/games/catchbloobloop/images/" + name)).as(name).isNull();
        }
    }

    /** Centre of the gaze target in its own coordinates. */
    private static double[] localCentre(GameHarness harness) {
        Node area = harness.find(CatchBlooBloopGameSmokeTest::isGazeArea);
        return FxToolkit.call(() -> new double[] {area.getBoundsInLocal().getCenterX(),
            area.getBoundsInLocal().getCenterY()});
    }

    /** Whether his box overlaps an element, whether he is drawn above the foreground, whether he hides behind one. */
    private static boolean[] depth(GameHarness harness) {
        MascotView view = (MascotView) harness.find(candidate -> candidate instanceof MascotView);
        return FxToolkit.call(() -> {
            javafx.scene.layout.Pane root = harness.context().root();
            Node holder = view.getParent();
            javafx.geometry.BoundingBox box = new javafx.geometry.BoundingBox(holder.getLayoutX() + 0.5,
                holder.getLayoutY() + 0.5, view.getSize() - 1, view.getSize() - 1);
            List<Node> elements = List.copyOf(root.lookupAll("." + Scenery.FOREGROUND_STYLE));
            boolean overlaps = elements.stream().anyMatch(element -> opaqueBounds(element).intersects(box));
            List<Node> layers = root.getChildrenUnmodifiable();
            boolean above = layers.indexOf(holder) > layers.indexOf(elements.getFirst().getParent());
            Object kind = holder.getProperties().get(BlooBloopHunt.HIDEOUT_KEY);
            boolean behind = kind instanceof net.gazeplay.games.catchbloobloop.logic.Hideouts.Kind hiding
                && hiding.behind();
            return new boolean[] {overlaps, above, behind};
        });
    }

    /**
     * A large BlooBloop on a small day screen: no normal place is clear of the elements, so he stands over one; he is
     * then drawn in front of the foreground, never hidden by it (unless he hides behind it on purpose).
     */
    @Test
    void aLargeBlooBloopOnASmallScreenIsNeverHiddenByAnElementAtANormalPlace() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.LARGE,
            settings(true, BackgroundStyle.LIGHT, MascotPreferences.DEFAULT))) {
            resize(harness, 1024, 768);
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            harness.waitFor(Duration.ofMillis(500));
            int goals = 0;
            int overlapping = 0;
            for (int round = 0; round < 5; round++) {
                boolean[] depth = depth(harness);
                if (depth[0] && !depth[2]) {
                    overlapping++;
                    assertThat(depth[1]).as("over an element at a normal place: in front of the foreground").isTrue();
                }
                if (depth[2]) {
                    assertThat(depth[1]).as("hiding behind an element").isFalse();
                }
                catchOnce(harness, ++goals);
                waitForPhase(harness, Phase.WAITING, Duration.ofSeconds(10));
                harness.waitFor(Duration.ofMillis(300));
            }
            assertThat(overlapping).as("the situation of the guardian's reserve happened").isPositive();
        }
    }

    /**
     * Eye-tracker mode with a mouse left still on him (pointer channel, never moving nor leaving): the still pointer
     * never catches him, the eye tracker does.
     */
    @Test
    void aStillMouseOnHimNeverStopsTheEyeTrackerFromCatchingHim() {
        try (GameHarness harness = GameHarness.launch(CatchBlooBloopGame.class, CatchBlooBloopVariant.MEDIUM, FAST)) {
            catchOnce(harness, 1);
            waitForPhase(harness, Phase.HIDDEN, REAPPEARANCE);
            // The mouse rests where he is about to reappear (it was there before him).
            double[] centre = localCentre(harness);
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.ENTERED, centre[0], centre[1]);
            waitForPhase(harness, Phase.WAITING, REAPPEARANCE);
            harness.waitFor(Duration.ofMillis(900));
            assertThat(harness.goalsReached()).as("the still mouse alone never catches him").isEqualTo(1);
            assertThat(gaugeShown(harness)).isFalse();
            harness.fixate(CatchBlooBloopGameSmokeTest::isGazeArea, CATCH);
            assertThat(harness.goalsReached()).as("the eye tracker catches him").isEqualTo(2);
            harness.pointer(CatchBlooBloopGameSmokeTest::isGazeArea, GazeEventType.EXITED, -20, -20);
        }
    }
}
