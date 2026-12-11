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
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsService;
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
    static volatile Launcher.LaunchOptions options = new Launcher.LaunchOptions(null, null, null, false, null, null);

    /** System property naming the GazePlay 1.x distribution (development: {@code -PlegacyHome=<dir>}). */
    static final String LEGACY_HOME_PROPERTY = "gazeplay.legacy.home";

    private FxGazeService gaze;
    private StatsService statistics;
    private Navigator navigator;

    @Override
    public void start(Stage stage) {
        Launcher.LaunchOptions launch = options;
        Path configFile = LegacySettingsReader.defaultProfileFile(Path.of(System.getProperty("user.home")));
        AppSettings read = LegacySettingsReader.read(configFile, Locale.getDefault());
        AppSettings settings = launch.gazeCursor() == null ? read
            : read.withGazeCursor(AppSettings.GazeCursor.parse(launch.gazeCursor()));
        String trackerSetting = launch.tracker() != null ? launch.tracker() : settings.eyeTracker();
        log.info("Settings from {}: tracker {}{}, fixation {} ms, locale {}", configFile, trackerSetting,
            settings.gazeDrivenCursor() ? " (gaze-driven cursor: " + settings.gazeCursor() + ")" : "",
            settings.game().fixationLength().toMillis(), settings.game().locale());

        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), settings.game().locale(),
            BundleTranslations.COMMON_BUNDLE);
        GameCatalog catalog = GameCatalog.discover(getClass().getClassLoader());
        log.info("{} games found", catalog.games().size());
        Optional<LegacyGames> legacy = LegacyGames.locate(legacyHome(), catalog, launch.user());

        StackPane root = new StackPane();
        root.getStyleClass().add("gazeplay-root");
        Scene scene = new Scene(root, 1280, 800);
        scene.getStylesheets().add(getClass().getResource("/net/gazeplay/app/gazeplay.css").toExternalForm());
        stage.setTitle("GazePlay");
        stage.setScene(scene);

        ScreenGeometryTracker screen = new ScreenGeometryTracker();
        gaze = new FxGazeService(GazeSources.forSetting(trackerSetting, screen));
        // Statistics of the default profile, as v1 (~/GazePlay/statistics); per profile once profiles exist.
        statistics = new StatsService(new StatsDirectory(
            StatsDirectory.defaultDirectory(Path.of(System.getProperty("user.home")))));
        navigator = new Navigator(root, settings, texts, catalog, legacy, gaze, statistics);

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

        startDirectly(launch, catalog, legacy);
    }

    /** {@code --game}: a v2 game, else a GazePlay 1.x game, else the menu. */
    private void startDirectly(Launcher.LaunchOptions launch, GameCatalog catalog, Optional<LegacyGames> legacy) {
        if (launch.game() == null) {
            navigator.showMenu();
            return;
        }
        Optional<GameDescriptor> direct = catalog.find(launch.game());
        if (direct.isPresent()) {
            GameDescriptor game = direct.get();
            try {
                navigator.startGame(game, launch.variant() == null ? game.variants().get(0)
                    : game.variant(launch.v2Variant()));
            } catch (IllegalArgumentException unknownVariant) {
                log.error("Cannot start {} directly", game.id(), unknownVariant);
                navigator.showMenu();
            }
            return;
        }
        Optional<net.gazeplay.legacy.LegacyGame> old = legacy.flatMap(games -> games.catalog().find(launch.game()));
        if (old.isPresent()) {
            navigator.showMenu();
            navigator.startLegacyGame(old.get(), launch.variant());
            return;
        }
        log.error("Unknown game {}", launch.game());
        navigator.showMenu();
        navigator.showNotice(launch.game() + " ?");
    }

    /**
     * {@value #LEGACY_HOME_PROPERTY} (development: {@code -PlegacyHome}), else {@code legacy/} next to the
     * application jars. Never a path relative to the working directory: programs found there would run.
     */
    private static Optional<Path> legacyHome() {
        String property = System.getProperty(LEGACY_HOME_PROPERTY);
        if (property != null && !property.isBlank()) {
            return Optional.of(Path.of(property));
        }
        try {
            Path code = Path.of(GazePlayApplication.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return Optional.of((java.nio.file.Files.isRegularFile(code) ? code.getParent() : code).resolve("legacy"));
        } catch (java.net.URISyntaxException | RuntimeException e) {
            log.warn("Cannot locate the application directory: GazePlay 1.x games are not available", e);
            return Optional.empty();
        }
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
            navigator.stopLegacyGame();
        }
        if (gaze != null) {
            gaze.close();
        }
        if (statistics != null) {
            // After leaveGame(): the last game's statistics are written before the application exits.
            statistics.close();
        }
    }
}
