package net.gazeplay.app;

import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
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
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/** The calibration check of the settings: 9 targets, a fixation gives a result, back returns to the settings. */
@Tag("fx")
class CalibrationScreenTest {

    @TempDir
    Path temp;

    private Stage stage;
    private StackPane root;
    private FxGazeService gaze;
    private StatsService statistics;
    private SettingsService service;
    private Navigator navigator;
    private final FakeTracker tracker = new FakeTracker();

    /** Opens the settings of a profile using {@code runningTracker}, then the calibration check from them. */
    private CalibrationScreen open(String runningTracker, Optional<GazeSource> source) {
        statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        GameCatalog catalog = GameCatalog.discover(getClass().getClassLoader());
        service = new SettingsService(ProfileSettings.load(Profiles.defaultProfile(temp), Locale.ENGLISH), null,
            runningTracker);
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.ENGLISH,
            BundleTranslations.COMMON_BUNDLE);
        return FxToolkit.call(() -> {
            root = new StackPane();
            stage = new Stage();
            Scene scene = new Scene(root, 1280, 800);
            scene.getStylesheets().add(getClass().getResource("/net/gazeplay/app/gazeplay.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
            gaze = new FxGazeService(source);
            gaze.start();
            navigator = new Navigator(root, service.settings(), texts, catalog, Optional.empty(), gaze, statistics);
            navigator.enableSettings(service);
            navigator.showSettings();
            root.applyCss();
            root.layout();
            ((Button) root.lookup("#settings-calibration-check")).fire();
            root.applyCss();
            root.layout();
            return navigator.calibrationCheck();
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
    void aPointerFixationOnTheActiveTargetGivesItsResultAndBackReturnsToTheSettings() throws Exception {
        CalibrationScreen screen = open(SettingsScreen.MOUSE, Optional.empty());
        assertThat(screen).isNotNull();
        for (int i = 0; i < 9; i++) {
            assertThat(lookup("#calibration-target-" + i)).as("target %d", i).isNotNull();
        }
        assertThat(FxToolkit.call(() -> ((Label) root.lookup("#calibration-status")).getText()))
            .startsWith("Mouse mode");
        assertThat(lookup("#calibration-tobii") != null).isEqualTo(CalibrationScreen.Os.current()
            != CalibrationScreen.Os.MAC_OS);

        // The pointer rests 10 px off the centre target (measured first): a still pointer counts at each frame.
        Point2D centre = FxToolkit.call(() -> screen.targetOnScreen(4).orElseThrow());
        move(centre.getX() + 10, centre.getY());
        waitFor("the result of the centre target", () -> screen.check().result(4) != null);
        Label result = (Label) lookup("#calibration-result-4");
        waitFor("its label", result::isVisible);
        assertThat(FxToolkit.call(result::getText)).startsWith("✓ Good: 10 px (");
        assertThat(FxToolkit.call(() -> result.getStyleClass().contains("calibration-good"))).isTrue();
        assertThat(screen.check().active()).isZero();
        assertThat(FxToolkit.call(() -> root.lookup("#calibration-gaze").isVisible())).isTrue();

        // Back, by click: the settings again, nothing of the check left.
        Node back = lookup("#calibration-back");
        FxToolkit.run(() -> Event.fireEvent(back, mouse(MouseEvent.MOUSE_PRESSED, 1, 1)));
        assertThat(FxToolkit.call(navigator::calibrationCheck)).isNull();
        assertThat(lookup("#calibration-check")).isNull();
        assertThat(lookup("#settings-calibration-check")).isNotNull();
        assertThat(FxToolkit.call(screen::registeredCount)).isZero();
        assertThat(FxToolkit.call(gaze::registeredCount)).isZero();
    }

    /**
     * A double press on "Back" (or the second click of TD Control after a fixation) must not also press "Cancel" of
     * the settings that appear under the pointer: their unsaved changes would be lost. Same guard on opening.
     */
    @Test
    void aSecondPressRightAfterOpeningOrClosingTheCheckIsIgnored() throws Exception {
        open(SettingsScreen.MOUSE, Optional.empty());
        Node back = lookup("#calibration-back");
        FxToolkit.run(() -> Event.fireEvent(back, mouse(MouseEvent.MOUSE_PRESSED, 1, 1)));
        assertThat(FxToolkit.call(navigator::calibrationCheck)).as("press right after opening").isNotNull();

        Thread.sleep(500);
        Node cancel = settingsCancel();
        FxToolkit.run(() -> {
            Event.fireEvent(back, mouse(MouseEvent.MOUSE_PRESSED, 1, 1));
            Event.fireEvent(cancel, mouse(MouseEvent.MOUSE_PRESSED, 1, 1));
        });
        assertThat(FxToolkit.call(navigator::calibrationCheck)).isNull();
        assertThat(lookup("#settings-calibration-check")).as("the settings, not cancelled").isNotNull();

        // Once the guard is over, "Cancel" works again.
        Thread.sleep(500);
        FxToolkit.run(() -> Event.fireEvent(cancel, mouse(MouseEvent.MOUSE_PRESSED, 1, 1)));
        assertThat(lookup("#settings-calibration-check")).isNull();
    }

    /** A pointer a little below a bottom target (imprecise gaze driving the cursor) never rests on a button. */
    @Test
    void theButtonsStayFarBelowTheBottomTargets() {
        CalibrationScreen screen = open(SettingsScreen.MOUSE, Optional.empty());
        double sceneHeight = FxToolkit.call(() -> root.getScene().getHeight());
        double lowestTarget = FxToolkit.call(() -> java.util.stream.IntStream.range(0, 9)
            .mapToDouble(i -> screen.targetOnScreen(i).orElseThrow().getY()).max().orElseThrow());
        double highestButton = FxToolkit.call(() -> java.util.stream.Stream.of("#calibration-restart",
                "#calibration-tobii", "#calibration-back")
            .map(root::lookup).filter(java.util.Objects::nonNull)
            .mapToDouble(button -> button.localToScreen(button.getBoundsInLocal()).getMinY()).min().orElseThrow());
        assertThat(highestButton - lowestTarget).isGreaterThanOrEqualTo(CalibrationScreen.BUTTON_GAP_RATIO * sceneHeight);
    }

    /** The "Cancel" tile of the settings, under the check. */
    private Node settingsCancel() {
        return FxToolkit.call(() -> root.lookupAll(".label").stream()
            .filter(node -> node instanceof Label label && label.getText().equals("Cancel")
                && !isInCheck(node))
            .findFirst().orElseThrow());
    }

    private static boolean isInCheck(Node node) {
        for (Node parent = node; parent != null; parent = parent.getParent()) {
            if ("calibration-check".equals(parent.getId())) {
                return true;
            }
        }
        return false;
    }

    @Test
    void theQuitKeyReturnsToTheSettings() {
        CalibrationScreen screen = open(SettingsScreen.MOUSE, Optional.empty());
        FxToolkit.run(navigator::leaveGame);
        assertThat(FxToolkit.call(navigator::calibrationCheck)).isNull();
        assertThat(lookup("#settings-calibration-check")).isNotNull();
        assertThat(FxToolkit.call(screen::registeredCount)).isZero();
        assertThat(FxToolkit.call(gaze::registeredCount)).isZero();
    }

    @Test
    void withATrackerOnlyItsSamplesAreMeasured() throws Exception {
        CalibrationScreen screen = open(SettingsScreen.TOBII, Optional.of(tracker));
        Point2D centre = FxToolkit.call(() -> screen.targetOnScreen(4).orElseThrow());
        // The caregiver's mouse on the target is never measured.
        move(centre.getX(), centre.getY());
        Thread.sleep(1600);
        assertThat(screen.check().result(4)).isNull();

        long end = System.nanoTime() + 1_600_000_000L;
        while (System.nanoTime() < end && screen.check().result(4) == null) {
            tracker.send(GazeSample.at(centre.getX() - 30, centre.getY() + 40, System.nanoTime(), "tobii"));
            Thread.sleep(10);
        }
        waitFor("the result of the tracker fixation", () -> screen.check().result(4) != null);
        assertThat(screen.check().result(4).pixels()).isCloseTo(50, org.assertj.core.api.Assertions.within(0.5));
    }

    @Test
    void aTrackerThatDoesNotAnswerIsSaid() throws Exception {
        tracker.status = GazeSourceStatus.UNAVAILABLE;
        open(SettingsScreen.TOBII, Optional.of(tracker));
        Label status = (Label) lookup("#calibration-status");
        waitFor("the warning", () -> status.getText().startsWith("The eye tracker does not answer"));
    }

    private Node lookup(String selector) {
        return FxToolkit.call(() -> root.lookup(selector));
    }

    private void move(double screenX, double screenY) {
        FxToolkit.run(() -> {
            Node view = navigator.calibrationCheck().view();
            Point2D local = view.screenToLocal(screenX, screenY);
            Event.fireEvent(view, new MouseEvent(MouseEvent.MOUSE_MOVED, local.getX(), local.getY(), screenX, screenY,
                MouseButton.NONE, 0, false, false, false, false, false, false, false, false, false, false, null));
        });
    }

    private static MouseEvent mouse(javafx.event.EventType<MouseEvent> type, double x, double y) {
        return new MouseEvent(type, x, y, x, y, MouseButton.PRIMARY, 1, false, false, false, false, true, false,
            false, false, false, false, null);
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
        private volatile GazeSourceStatus status = GazeSourceStatus.RUNNING;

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
            return status;
        }

        void send(GazeSample sample) {
            GazeSink target = sink;
            if (target != null) {
                target.accept(sample);
            }
        }
    }
}
