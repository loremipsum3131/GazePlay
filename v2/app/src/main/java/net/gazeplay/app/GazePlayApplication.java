package net.gazeplay.app;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.gaze.GazeSources;
import net.gazeplay.core.gaze.ScreenGeometryTracker;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.settings.LegacySettingsReader;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.sdk.GameDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/** The JavaFX application: one window, one JVM, the menu and the games (ADR-0002). */
public final class GazePlayApplication extends Application {

    private static final Logger log = LoggerFactory.getLogger(GazePlayApplication.class);

    /** Set by {@link Launcher} before {@link Application#launch}. */
    static volatile Launcher.LaunchOptions options = new Launcher.LaunchOptions(null, null, null, false);

    private FxGazeService gaze;
    private Navigator navigator;

    @Override
    public void start(Stage stage) {
        Launcher.LaunchOptions launch = options;
        Path configFile = LegacySettingsReader.defaultProfileFile(Path.of(System.getProperty("user.home")));
        AppSettings settings = LegacySettingsReader.read(configFile, Locale.getDefault());
        String trackerSetting = launch.tracker() != null ? launch.tracker() : settings.eyeTracker();
        log.info("Settings from {}: tracker {}, fixation {} ms, locale {}", configFile, trackerSetting,
            settings.game().fixationLength().toMillis(), settings.game().locale());

        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), settings.game().locale(),
            BundleTranslations.COMMON_BUNDLE);
        GameCatalog catalog = GameCatalog.discover(getClass().getClassLoader());
        log.info("{} games found", catalog.games().size());

        StackPane root = new StackPane();
        root.getStyleClass().add("gazeplay-root");
        Scene scene = new Scene(root, 1280, 800);
        scene.getStylesheets().add(getClass().getResource("/net/gazeplay/app/gazeplay.css").toExternalForm());
        stage.setTitle("GazePlay");
        stage.setScene(scene);

        ScreenGeometryTracker screen = new ScreenGeometryTracker();
        gaze = new FxGazeService(GazeSources.forSetting(trackerSetting, screen));
        navigator = new Navigator(root, settings, texts, catalog, gaze);

        KeyCode quitKey = parseKey(settings.quitKey());
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            // Only the configured key, as in v1: Escape stays the JavaFX "leave full screen" key.
            if (event.getCode() == quitKey) {
                navigator.leaveGame();
            }
        });

        stage.setFullScreen(!launch.windowed());
        stage.show();
        screen.track(stage);
        gaze.start();
        warnOnceIfTrackerUnavailable(texts);
        if (!GazeSources.isAvailable(trackerSetting)) {
            // EyeTribe is still configured by some users: tell them, never switch silently (GAZE-COMPAT §1).
            navigator.showNotice(texts.text("tracker.notSupported", trackerSetting));
        }

        Optional<GameDescriptor> direct = Optional.ofNullable(launch.game()).flatMap(catalog::find);
        if (launch.game() != null && direct.isEmpty()) {
            log.error("Unknown game {}", launch.game());
            navigator.showNotice(launch.game() + " ?");
        }
        direct.ifPresentOrElse(game -> {
            try {
                navigator.startGame(game, launch.variant() == null ? game.variants().get(0) : game.variant(launch.variant()));
            } catch (IllegalArgumentException unknownVariant) {
                log.error("Cannot start {} directly", game.id(), unknownVariant);
                navigator.showMenu();
            }
        }, navigator::showMenu);
    }

    /** GAZE-COMPAT invariant 5: one non-blocking warning, never a dialog in the middle of a game. */
    private void warnOnceIfTrackerUnavailable(BundleTranslations texts) {
        gaze.trackerStatusProperty().addListener(new javafx.beans.value.ChangeListener<>() {
            @Override
            public void changed(javafx.beans.value.ObservableValue<? extends GazeSourceStatus> observable,
                                GazeSourceStatus oldValue, GazeSourceStatus newValue) {
                if (newValue == GazeSourceStatus.UNAVAILABLE) {
                    observable.removeListener(this);
                    navigator.showNotice(texts.text("tracker.unavailable"));
                }
            }
        });
    }

    private static KeyCode parseKey(String name) {
        try {
            return KeyCode.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.warn("Unknown QUIT_KEY {}, using Q", name);
            return KeyCode.Q;
        }
    }

    @Override
    public void stop() {
        if (navigator != null) {
            navigator.leaveGame();
        }
        if (gaze != null) {
            gaze.close();
        }
    }
}
