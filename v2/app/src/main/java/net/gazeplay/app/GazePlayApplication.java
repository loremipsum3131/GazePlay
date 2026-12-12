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
import net.gazeplay.core.settings.Profile;
import net.gazeplay.core.settings.ProfileSettings;
import net.gazeplay.core.settings.Profiles;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.sdk.GameDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The JavaFX application: one window, one JVM, the menu and the games (ADR-0002).
 * <p>
 * Profiles as in v1: {@code --default-user} or {@code --user <name>} choose the profile; otherwise, when there
 * are named profiles, the player chooses on the profile screen. The eye tracker is that of the profile chosen;
 * the profile screen itself uses the default profile's settings.
 */
public final class GazePlayApplication extends Application {

    private static final Logger log = LoggerFactory.getLogger(GazePlayApplication.class);

    /** Set by {@link Launcher} before {@link Application#launch}. */
    static volatile Launcher.LaunchOptions options =
        new Launcher.LaunchOptions(null, null, null, false, null, false, null);

    /** System property naming the GazePlay 1.x distribution (development: {@code -PlegacyHome=<dir>}). */
    static final String LEGACY_HOME_PROPERTY = "gazeplay.legacy.home";

    private FxGazeService gaze;
    private StatsService statistics;
    /** The games' data of the profile in use (ADR-0014). */
    private net.gazeplay.core.data.GameDataStore gameData;
    private Navigator navigator;
    private SettingsService settingsService;
    private StartupProfile startup;
    /** The profile chosen at start-up, or the default profile when the player chooses. */
    private ProfileSettings firstProfile;
    /** Profiles offered on the profile screen (read only when it is shown). */
    private ProfileScreen.Choice defaultChoice;
    private List<ProfileScreen.Choice> choices = List.of();
    private KeyCode quitKey = KeyCode.Q;
    /** The v2 games, found by {@link #init()}. */
    private GameCatalog catalog;
    /** The GazePlay 1.x games not ported yet, for the default profile, found by {@link #init()}. */
    private Optional<LegacyGames> legacyGames = Optional.empty();

    /**
     * Reads the profiles and their settings, the game catalog and the GazePlay 1.x distribution (its manifest,
     * {@code lib/}): launcher thread, never the JavaFX thread (I/O).
     */
    @Override
    public void init() {
        Launcher.LaunchOptions launch = options;
        Path home = Path.of(System.getProperty("user.home"));
        boolean chosen = launch.defaultUser() || launch.user() != null;
        List<Profile> profiles = chosen ? List.of() : Profiles.list(home);
        startup = StartupProfile.resolve(home, launch.user(), launch.defaultUser(), profiles);
        firstProfile = ProfileSettings.load(startup.profile().orElse(Profiles.defaultProfile(home)),
            Locale.getDefault());
        if (startup.ask()) {
            defaultChoice = new ProfileScreen.Choice(firstProfile, firstProfile.picture());
            choices = profiles.stream()
                .map(profile -> ProfileSettings.load(profile, Locale.getDefault()))
                .map(settings -> new ProfileScreen.Choice(settings, settings.picture()))
                .toList();
            log.info("{} profiles: the player chooses", choices.size());
        }
        catalog = GameCatalog.discover(getClass().getClassLoader());
        log.info("{} games found", catalog.games().size());
        // A location given explicitly (development) may have no manifest; the shipped legacy/ must have one.
        boolean manifestRequired = isBlank(System.getProperty(LEGACY_HOME_PROPERTY));
        legacyGames = LegacyGames.locate(legacyHome(), manifestRequired, catalog);
        preloadMascot();
    }

    /**
     * Reads the SVG files of BlooBloop now, on the launcher thread, so that the first mascot shown never parses
     * them on the JavaFX thread (ADR-0016). A broken file is logged and never stops the start-up.
     */
    static void preloadMascot() {
        try {
            net.gazeplay.sdk.mascot.MascotLibrary.preload();
        } catch (net.gazeplay.sdk.mascot.MascotFormatException | ExceptionInInitializerError e) {
            log.error("BlooBloop mascot files cannot be read: no mascot can be shown", e);
        }
    }

    @Override
    public void start(Stage stage) {
        Launcher.LaunchOptions launch = options;
        StackPane root = new StackPane();
        root.getStyleClass().add("gazeplay-root");
        Scene scene = new Scene(root, 1280, 800);
        scene.getStylesheets().add(getClass().getResource("/net/gazeplay/app/gazeplay.css").toExternalForm());
        stage.setTitle("GazePlay");
        stage.setScene(scene);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            // Only the configured key, as in v1: Escape stays the JavaFX "leave full screen" key.
            if (event.getCode() == quitKey && navigator != null) {
                navigator.leaveGame();
            }
        });

        ScreenGeometryTracker screen = new ScreenGeometryTracker();
        stage.setFullScreen(!launch.windowed());
        stage.show();
        screen.track(stage);

        if (!startup.ask()) {
            begin(root, screen, firstProfile, null);
            return;
        }
        // The profile screen uses the default profile's settings, as in v1.
        AppSettings settings = withOverride(firstProfile.settings(), launch);
        FxGazeService screenGaze = new FxGazeService(GazeSources.forSetting(trackerSetting(settings, launch), screen));
        gaze = screenGaze;
        screenGaze.start();
        screenGaze.watchPointer(scene);
        ProfileScreen profiles = new ProfileScreen(screenGaze, settings, texts(settings));
        root.getChildren().setAll(profiles.view(defaultChoice, choices, chosen -> {
            profiles.close();
            begin(root, screen, chosen, screenGaze);
        }));
        // The player may be choosing alone, by gaze: say at once that the eye tracker does not answer.
        profiles.warnOnceIfTrackerUnavailable();
        String profileTracker = trackerSetting(settings, launch);
        if (!GazeSources.isAvailable(profileTracker)) {
            profiles.showNotice(texts(settings).text("tracker.notSupported", profileTracker));
        }
    }

    /**
     * Starts the menu (or {@code --game}) with {@code profile}.
     *
     * @param running gaze service of the profile screen (null without it), kept when the profile uses the same
     *                eye tracker
     */
    private void begin(StackPane root, ScreenGeometryTracker screen, ProfileSettings profile, FxGazeService running) {
        Launcher.LaunchOptions launch = options;
        AppSettings settings = withOverride(profile.settings(), launch);
        String trackerSetting = trackerSetting(settings, launch);
        log.info("Profile {} ({}): tracker {}{}, fixation {} ms, locale {}",
            profile.profile().isDefault() ? "default" : profile.profile().name(), profile.profile().settingsFile(),
            trackerSetting, settings.gazeDrivenCursor() ? " (gaze-driven cursor: " + settings.gazeCursor() + ")" : "",
            settings.game().fixationLength().toMillis(), settings.game().locale());

        BundleTranslations texts = texts(settings);
        // Found in init(), off the JavaFX thread; only the profile name changes here.
        Optional<LegacyGames> legacy = legacyGames.map(games -> games.forUser(profile.profile().name()));

        if (running != null
            && sameTracker(trackerSetting(withOverride(firstProfile.settings(), launch), launch), trackerSetting)) {
            gaze = running;
        } else {
            if (running != null) {
                // The profile uses another tracker: the mouse instead of Tobii or the reverse, never a Tobii
                // connection closed and reopened. The previous service stops its tracker in the background.
                running.close();
            }
            gaze = new FxGazeService(GazeSources.forSetting(trackerSetting, screen));
            gaze.start();
            gaze.watchPointer(root.getScene());
        }
        // Statistics of the chosen profile, where v1 kept them: <profile folder>/statistics (ADR-0011), confined
        // to the profile folder, which may be a link followed as in v1.
        if (statistics != null) {
            statistics.close();
        }
        statistics = new StatsService(new StatsDirectory(profile.profile().directory().resolve("statistics"),
            profile.profile().directory()));
        // STATS_RETENTION_DAYS (ADR-0012): old v2 sessions deleted in the background, after nothing else.
        purgeOldStatistics(statistics, settings.statistics());
        navigator = new Navigator(root, settings, texts, catalog, legacy, gaze, statistics);
        // "Let's sing" (ADR-0017): its videos open in the default browser, only once the profile turned it on.
        navigator.openVideosWith(VideoBrowser.of(getHostServices()));
        // The games' data (high scores), in <profile folder>/data/<game id>, as v1 kept the user data of its games
        // (ADR-0014). The previous profile's store finishes its writes in the background.
        if (gameData != null) {
            gameData.closeLater();
        }
        gameData = new net.gazeplay.core.data.GameDataStore(profile.profile().directory());
        navigator.storeGameDataIn(gameData);
        settingsService = new SettingsService(profile,
            launch.gazeCursor() == null ? null : AppSettings.GazeCursor.parse(launch.gazeCursor()), trackerSetting);
        navigator.enableSettings(settingsService);
        quitKey = parseKey(settings.quitKey());

        warnOnceIfTrackerUnavailable(texts);
        if (!GazeSources.isAvailable(trackerSetting)) {
            // EyeTribe is still configured by some users: tell them, never switch silently (GAZE-COMPAT §1).
            navigator.showNotice(texts.text("tracker.notSupported", trackerSetting));
        }
        startDirectly(launch, catalog, legacy);
        if (startup.invalidUser() != null) {
            navigator.showNotice(texts.text("profiles.invalid", startup.invalidUser(),
                texts.text(startup.invalidReason().messageKey())));
        }
    }

    @SuppressWarnings("FutureReturnValueIgnored") // StatsService.purge logs its failures.
    private static void purgeOldStatistics(StatsService statistics, net.gazeplay.core.stats.StatsPolicy policy) {
        statistics.purge(policy);
    }

    private BundleTranslations texts(AppSettings settings) {
        return BundleTranslations.load(getClass().getClassLoader(), settings.game().locale(),
            BundleTranslations.COMMON_BUNDLE);
    }

    private static AppSettings withOverride(AppSettings settings, Launcher.LaunchOptions launch) {
        return launch.gazeCursor() == null ? settings
            : settings.withGazeCursor(AppSettings.GazeCursor.parse(launch.gazeCursor()));
    }

    private static String trackerSetting(AppSettings settings, Launcher.LaunchOptions launch) {
        return launch.tracker() != null ? launch.tracker() : settings.eyeTracker();
    }

    /** Whether two {@code EYE_TRACKER} values open the same source (values other than tobii mean the mouse). */
    static boolean sameTracker(String a, String b) {
        return trackerSource(a).equals(trackerSource(b));
    }

    private static String trackerSource(String setting) {
        String value = setting.trim().toLowerCase(Locale.ROOT);
        return value.equals("tobii") ? value : "mouse";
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

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** GAZE-COMPAT invariant 5: one non-blocking warning, never a dialog in the middle of a game. */
    private void warnOnceIfTrackerUnavailable(BundleTranslations texts) {
        if (gaze.trackerStatusProperty().get() == GazeSourceStatus.UNAVAILABLE) {
            // Already known on the profile screen, whose service is kept.
            navigator.showNotice(texts.text("tracker.unavailable"));
            return;
        }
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

    static KeyCode parseKey(String name) {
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
            navigator.close();
        }
        if (settingsService != null) {
            // A write in progress completes on its own (non-daemon thread).
            settingsService.close();
        }
        if (gaze != null) {
            gaze.close();
        }
        if (statistics != null) {
            // After leaveGame(): the last game's statistics are written before the application exits.
            statistics.close();
        }
        if (gameData != null) {
            // Waits a few seconds at most for a high score saved at the very end.
            gameData.close();
        }
    }
}
