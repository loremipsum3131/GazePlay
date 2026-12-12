package net.gazeplay.app;

import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import javafx.scene.transform.Translate;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.ProfileSettings;
import net.gazeplay.core.settings.Profiles;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSink;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.sdk.mascot.Emotion;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BlooBloop Studio: opened from the settings, its controls chosen by fixation (eye tracker simulated), its gaze
 * following read only, the preferences written to the profile, back (button or quit key) without any leak.
 */
@Tag("fx")
class MascotStudioTest {

    @TempDir
    Path temp;

    private Stage stage;
    private StackPane root;
    private FxGazeService gaze;
    private StatsService statistics;
    private SettingsService service;
    private Navigator navigator;
    private final FakeTracker tracker = new FakeTracker();
    private final java.util.List<Integer> notes = new java.util.concurrent.CopyOnWriteArrayList<>();
    private final java.util.concurrent.atomic.AtomicInteger closedSounds = new java.util.concurrent.atomic.AtomicInteger();

    @BeforeEach
    void profileWithAShortFixation() throws Exception {
        Path file = Profiles.defaultProfile(temp).settingsFile();
        Files.createDirectories(file.getParent());
        Files.writeString(file, "FIXATION_LENGTH=300\nEYE_TRACKER=tobii\nLANGUAGE=fra\n");
    }

    private MascotStudio open() {
        return open(1600, 1000);
    }

    private MascotStudio open(double width, double height) {
        statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        GameCatalog catalog = GameCatalog.discover(getClass().getClassLoader());
        service = new SettingsService(ProfileSettings.load(Profiles.defaultProfile(temp), Locale.ENGLISH), null,
            "tobii");
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.FRENCH,
            BundleTranslations.COMMON_BUNDLE);
        return FxToolkit.call(() -> {
            root = new StackPane();
            stage = new Stage();
            Scene scene = new Scene(root, width, height);
            scene.getStylesheets().add(getClass().getResource("/net/gazeplay/app/gazeplay.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
            gaze = new FxGazeService(Optional.of(tracker));
            gaze.start();
            navigator = new Navigator(root, service.settings(), texts, catalog, Optional.empty(), gaze, statistics);
            navigator.enableSettings(service);
            // Never the real synthesizer in tests: the notes are recorded.
            navigator.useStudioSound(volume -> new MascotStudio.Sound(new net.gazeplay.sdk.Audio() {
                @Override
                public void play(String path) {
                    // Not used.
                }

                @Override
                public void note(int program, int key) {
                    notes.add(key);
                }

                @Override
                public void pauseBackgroundMusic() {
                    // Not used.
                }
            }, closedSounds::incrementAndGet));
            navigator.showSettings();
            root.applyCss();
            root.layout();
            ((Button) root.lookup("#settings-mascot-studio")).fire();
            root.applyCss();
            root.layout();
            return navigator.mascotStudio();
        });
    }

    @AfterEach
    void close() {
        FxToolkit.run(() -> {
            if (navigator != null) {
                navigator.close();
            }
            if (gaze != null) {
                gaze.close();
            }
            if (stage != null) {
                stage.close();
            }
        });
        if (service != null) {
            service.close();
        }
        if (statistics != null) {
            statistics.close();
        }
    }

    @Test
    void choicesByFixationAreSavedForTheProfileAndBackLeavesNothing() throws Exception {
        MascotStudio studio = open();
        assertThat(studio).isNotNull();
        assertThat(lookup("#mascot-studio")).isNotNull();
        for (Emotion emotion : Emotion.values()) {
            assertThat(lookup("#mascot-emotion-" + emotion.name())).as(emotion.name()).isNotNull();
        }

        fixate(studio, "mascot-emotion-SAD", () -> studio.mascot().getEmotion() == Emotion.SAD);
        assertThat(FxToolkit.call(() -> ((javafx.scene.control.Label) root.lookup("#mascot-studio-status")).getText()))
            .startsWith("Émotion : Triste");

        fixate(studio, "mascot-section-COLOURS", () -> root.lookup("#mascot-colour-OCEAN") != null);
        fixate(studio, "mascot-colour-OCEAN", () -> "#427BE5".equals(studio.preferences().color()));
        assertThat(FxToolkit.call(() -> studio.mascot().getPalette().bodyHex())).isEqualTo("#427BE5");
        assertThat(FxToolkit.call(() -> studio.mascot().getEmotion())).as("the emotion is kept").isEqualTo(Emotion.SAD);

        fixate(studio, "mascot-section-DISPLAY", () -> root.lookup("#mascot-size-larger") != null);
        fixate(studio, "mascot-size-larger", () -> studio.preferences().sizePercent() == 125);
        assertThat(FxToolkit.call(() -> studio.mascot().getSize())).isEqualTo(MascotStudio.BASE_SIZE * 1.25);

        fixate(studio, "mascot-save", () -> !((javafx.scene.control.Label) root.lookup("#mascot-studio-saved"))
            .getText().isEmpty());
        Path file = Profiles.defaultProfile(temp).settingsFile();
        waitFor("the profile written", () -> {
            try {
                return Files.readString(file).contains("MASCOT_COLOR=\\#427BE5");
            } catch (java.io.IOException e) {
                return false;
            }
        });
        assertThat(Files.readString(file)).contains("MASCOT_SIZE=125").contains("FIXATION_LENGTH=300");
        assertThat(service.settings().game().mascot().color()).isEqualTo("#427BE5");

        fixate(studio, "mascot-back", () -> navigator.mascotStudio() == null);
        assertThat(lookup("#mascot-studio")).isNull();
        assertThat(lookup("#settings-mascot-studio")).as("back to the settings").isNotNull();
        assertThat(FxToolkit.call(studio::registeredCount)).isZero();
        assertThat(FxToolkit.call(gaze::registeredCount)).isZero();
        assertThat(FxToolkit.call(() -> studio.mascot().activeAnimationCount())).isZero();
    }

    @Test
    void theMascotFollowsTheGazeAndLooksAheadWithoutIt() throws Exception {
        MascotStudio studio = open();
        fixate(studio, "mascot-section-GAZE", () -> root.lookup("#mascot-follow") != null);
        fixate(studio, "mascot-follow", () -> label("#mascot-follow").endsWith("oui"));
        // Far to the left of the mascot: its pupils go left.
        Point2D stage = FxToolkit.call(() -> studio.centreOnScreen("mascot-studio-stage"));
        sendFor(stage.getX() - 600, stage.getY(), 400);
        waitFor("the pupils looking left", () -> pupilX(studio) < -2);
        // An invalid sample (blink, user absent): back to rest, no emotion change.
        tracker.send(GazeSample.invalid(System.nanoTime(), "tobii"));
        waitFor("the pupils back", () -> Math.abs(pupilX(studio)) < 0.01);
        assertThat(FxToolkit.call(() -> studio.mascot().getEmotion())).isEqualTo(Emotion.HAPPY);
        // No sample any more: back to rest after the timeout.
        sendFor(stage.getX() + 600, stage.getY(), 300);
        waitFor("the pupils looking right", () -> pupilX(studio) > 2);
        waitFor("the pupils back after the timeout", () -> Math.abs(pupilX(studio)) < 0.01);
        assertThat(FxToolkit.call(() -> studio.mascot().getEmotion())).isEqualTo(Emotion.HAPPY);
    }

    @Test
    void aFixationOnTheInteractiveMascotMakesItCelebrateAndTheQuitKeyReleasesIt() throws Exception {
        MascotStudio studio = open();
        fixate(studio, "mascot-section-GAZE", () -> root.lookup("#mascot-interactive") != null);
        int tiles = FxToolkit.call(gaze::registeredCount);
        fixate(studio, "mascot-interactive", () -> label("#mascot-interactive").endsWith("oui"));
        assertThat(FxToolkit.call(gaze::registeredCount)).as("one hover, one fixation (both channels)")
            .isEqualTo(tiles + 4);
        Point2D mascot = FxToolkit.call(() -> {
            Node area = studio.mascot().gazeArea();
            javafx.geometry.Bounds bounds = area.localToScreen(area.getBoundsInLocal());
            return new Point2D(bounds.getCenterX(), bounds.getCenterY());
        });
        // A glance is not an activation.
        sendFor(mascot.getX(), mascot.getY(), 150);
        away(300);
        assertThat(FxToolkit.call(() -> studio.mascot().isPlaying())).isFalse();
        long end = System.nanoTime() + 3_000_000_000L;
        while (System.nanoTime() < end && !FxToolkit.call(() -> studio.mascot().isPlaying())) {
            tracker.send(GazeSample.at(mascot.getX(), mascot.getY(), System.nanoTime(), "tobii"));
            Thread.sleep(10);
        }
        assertThat(FxToolkit.call(() -> studio.mascot().isPlaying())).as("celebrating").isTrue();

        FxToolkit.run(navigator::leaveGame);
        assertThat(FxToolkit.call(navigator::mascotStudio)).isNull();
        assertThat(lookup("#settings-mascot-studio")).isNotNull();
        assertThat(FxToolkit.call(studio::registeredCount)).isZero();
        assertThat(FxToolkit.call(gaze::registeredCount)).isZero();
    }

    @Test
    void theActionsAreWholeInTheWindowOnEveryScreenAndChosenByFixation() throws Exception {
        MascotStudio studio = open(1024, 768);
        assertActionsInside(1024, 768);
        assertThat(FxToolkit.call(studio::stageScale)).as("a smaller stage on a small screen").isLessThan(1);
        fixate(studio, "mascot-save", () -> !((javafx.scene.control.Label) root.lookup("#mascot-studio-saved"))
            .getText().isEmpty());
        for (double[] size : new double[][] {{1280, 800}, {1366, 768}, {1920, 1080}, {1024, 768}}) {
            FxToolkit.run(() -> {
                stage.setWidth(size[0]);
                stage.setHeight(size[1]);
            });
            waitFor("the window of " + size[0] + " x " + size[1],
                () -> root.getWidth() == size[0] && root.getHeight() == size[1]);
            FxToolkit.run(() -> {
                root.applyCss();
                root.layout();
            });
            assertActionsInside(size[0], size[1]);
        }
        fixate(studio, "mascot-back", () -> navigator.mascotStudio() == null);
    }

    /** Save and back entirely in the window, at least 24 pixels above its bottom edge. */
    private void assertActionsInside(double width, double height) {
        for (String id : java.util.List.of("#mascot-save", "#mascot-back")) {
            javafx.geometry.Bounds bounds = FxToolkit.call(() -> {
                Node tile = root.lookup(id);
                return tile.localToScene(tile.getBoundsInLocal());
            });
            String where = id + " in " + width + " x " + height;
            assertThat(bounds.getMinX()).as(where).isGreaterThanOrEqualTo(0);
            assertThat(bounds.getMinY()).as(where).isGreaterThanOrEqualTo(0);
            assertThat(bounds.getMaxX()).as(where).isLessThanOrEqualTo(width);
            assertThat(bounds.getMaxY()).as(where).isLessThanOrEqualTo(height - 24);
            assertThat(bounds.getHeight()).as(where + ": its whole size")
                .isGreaterThanOrEqualTo(MascotStudio.TILE_HEIGHT);
        }
    }

    /** The label of a tile; JavaFX thread (used in the conditions of {@link #fixate}). */
    @Test
    void theGreetingIsTriedSavedWithItsNameAndItsNotesAreReleased() throws Exception {
        MascotStudio studio = open();
        fixate(studio, "mascot-section-GREETING", () -> root.lookup("#mascot-greet") != null);
        fixate(studio, "mascot-greet", () -> studio.mascot().isSpeaking());
        assertThat(FxToolkit.call(() -> bubbleText(studio))).as("no USER_NAME in this profile").isEqualTo("Bonjour !");
        waitFor("the notes", () -> notes.size() == 2);
        FxToolkit.run(() -> ((javafx.scene.control.TextField) root.lookup("#mascot-greet-name")).setText("Alex"));
        FxToolkit.run(studio::greet);
        assertThat(FxToolkit.call(() -> bubbleText(studio))).isEqualTo("Bonjour Alex !");
        waitFor("the notes of the second greeting", () -> notes.size() == 2 + 5);
        fixate(studio, "mascot-greet-at-start", () -> studio.preferences().greeting());
        fixate(studio, "mascot-save", () -> !((javafx.scene.control.Label) root.lookup("#mascot-studio-saved"))
            .getText().isEmpty());
        Path file = Profiles.defaultProfile(temp).settingsFile();
        waitFor("the profile written", () -> {
            try {
                return Files.readString(file).contains("MASCOT_GREETING_NAME=Alex");
            } catch (java.io.IOException e) {
                return false;
            }
        });
        assertThat(Files.readString(file)).contains("MASCOT_GREETING=true");
        FxToolkit.run(navigator::leaveGame);
        assertThat(closedSounds.get()).as("the notes released with the studio").isEqualTo(1);
        assertThat(FxToolkit.call(studio::registeredCount)).isZero();
        assertThat(FxToolkit.call(() -> studio.mascot().activeAnimationCount())).isZero();
    }

    private static String bubbleText(MascotStudio studio) {
        return ((javafx.scene.control.Label) studio.mascot().lookup(".mascot-bubble-text")).getText();
    }

    private String label(String selector) {
        Node tile = root.lookup(selector);
        return tile.lookupAll(".tile-label").stream().map(n -> ((javafx.scene.control.Label) n).getText())
            .findFirst().orElse("");
    }

    private static double pupilX(MascotStudio studio) {
        Node pupils = studio.mascot().lookup(".mascot-pupil-left");
        return pupils == null ? 0 : ((Translate) pupils.getTransforms().get(0)).getX();
    }

    /**
     * The eye tracker looks elsewhere long enough to arm the tile (armed only after the gaze left it), then at its
     * centre until {@code done} holds (button timing: 300 ms + the 300 ms fixation of the profile).
     */
    private void fixate(MascotStudio studio, String id, BooleanSupplier done) throws Exception {
        away(350);
        Point2D centre = FxToolkit.call(() -> studio.centreOnScreen(id));
        long end = System.nanoTime() + 4_000_000_000L;
        while (!FxToolkit.call(done::getAsBoolean)) {
            assertThat(System.nanoTime()).as("fixation on " + id).isLessThan(end);
            tracker.send(GazeSample.at(centre.getX(), centre.getY(), System.nanoTime(), "tobii"));
            Thread.sleep(10);
        }
        away(100);
    }

    /** Looks at the bottom left corner of the window, on no control. */
    private void away(long millis) throws InterruptedException {
        Point2D corner = FxToolkit.call(() -> root.localToScreen(5, 995));
        sendFor(corner.getX(), corner.getY(), millis);
    }

    private void sendFor(double x, double y, long millis) throws InterruptedException {
        long end = System.nanoTime() + millis * 1_000_000L;
        while (System.nanoTime() < end) {
            tracker.send(GazeSample.at(x, y, System.nanoTime(), "tobii"));
            Thread.sleep(10);
        }
    }

    private Node lookup(String selector) {
        return FxToolkit.call(() -> root.lookup(selector));
    }

    private static void waitFor(String what, BooleanSupplier condition) throws InterruptedException {
        long end = System.nanoTime() + 5_000_000_000L;
        while (!FxToolkit.call(condition::getAsBoolean)) {
            assertThat(System.nanoTime()).as("waiting for " + what).isLessThan(end);
            Thread.sleep(20);
        }
    }

    /** An eye tracker driven by the test. */
    private static final class FakeTracker implements GazeSource {
        private volatile GazeSink sink;

        @Override
        public String id() {
            return "tobii";
        }

        @Override
        public void start(GazeSink target) {
            sink = target;
        }

        @Override
        public void stop() {
            sink = null;
        }

        @Override
        public GazeSourceStatus status() {
            return GazeSourceStatus.RUNNING;
        }

        void send(GazeSample sample) {
            GazeSink target = sink;
            if (target != null) {
                target.accept(sample);
            }
        }
    }
}
