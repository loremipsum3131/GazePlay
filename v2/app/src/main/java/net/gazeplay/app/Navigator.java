package net.gazeplay.app;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.catalog.MenuOrder;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.gaze.GazeSources;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.session.DefaultGameScope;
import net.gazeplay.core.session.GameSession;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.sing.HttpThumbnailFetcher;
import net.gazeplay.core.sing.SingThumbnails;
import net.gazeplay.core.sing.SingVideo;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.legacy.LegacyCatalog;
import net.gazeplay.legacy.LegacyGame;
import net.gazeplay.legacy.LegacyLaunch;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Screens of the application: menu, variant choice, game. Nothing here depends on a particular game
 * (ADR-0004): names, variants and thumbnails come from each game's descriptor and resources.
 * <p>
 * Choosing a game (menu, variants, back) works by click or by gaze fixation, so that a player can choose
 * alone (product decision of 2026-12-11; v1 was click only). With a gaze-driven cursor (GAZE_DRIVEN_CURSOR),
 * tiles are selected by fixation only and the home button asks for a confirmation or is replaced by the quit
 * key. Otherwise the in-game home button stays click only:
 * a gaze following a target into a corner must never leave the game. Every gaze registration of a screen
 * lives in that screen's scope and is released when leaving it.
 * <p>
 * GazePlay 1.x games not ported yet are listed with the others and run by the 1.x distribution in their own
 * process and window (ADR-0010); this window then shows a screen without gaze targets until they end.
 */
final class Navigator {

    private static final Logger log = LoggerFactory.getLogger(Navigator.class);
    private static final double TILE_WIDTH = 280;
    private static final double THUMBNAIL_WIDTH = TILE_WIDTH - 24;
    /** Thumbnails are about 2:1; the box keeps every tile the same size, loaded or not. */
    private static final double THUMBNAIL_HEIGHT = THUMBNAIL_WIDTH / 2;
    private static final long SCREEN_CHANGE_GUARD_NANOS = 400_000_000L;
    private static final String MENU_ID = "menu";
    /** Tiles of the "Let's sing" screen: large, a 16:9 picture. */
    private static final double SONG_TILE_WIDTH = 400;
    private static final double SONG_PICTURE_WIDTH = SONG_TILE_WIDTH - 24;
    private static final double SONG_PICTURE_HEIGHT = SONG_PICTURE_WIDTH * 9 / 16;

    private final StackPane root;
    /** Replaced by the settings screen: the next screen and the next game use the new settings. */
    private AppSettings settings;
    private BundleTranslations texts;
    private SettingsService settingsService;
    private final GameCatalog catalog;
    private final Optional<LegacyGames> legacy;
    private final FxGazeService gaze;
    private final StatsService statistics;
    /** Decoded once per run, at tile size: the menu is shown again after every game. */
    private final Map<String, Image> thumbnails = new HashMap<>();
    /** The GazePlay logo of the home screen, decoded once per run. */
    private Image logo;
    /** Runs the 1.x games (empty without a 1.x distribution). */
    private final Optional<LegacyRunner> legacyRunner;
    private final HomeConfirmation homeConfirmation = new HomeConfirmation();
    private Runnable quitApplication = Platform::exit;
    private final StackPane content = new StackPane();
    private final VBox notices = new VBox(8);
    private long screenShownAt;
    private DefaultGameScope screenScope = new DefaultGameScope();
    private GameSession session;
    /** Numbers chosen on the variant screens ({@link net.gazeplay.sdk.NumberedVariant}), by game id, for this run. */
    private final Map<String, Integer> variantNumbers = new HashMap<>();
    /** Folders chosen on the variant screens ({@link net.gazeplay.sdk.UserFolderVariant}), by game id, for this run. */
    private final Map<String, String> variantFolders = new HashMap<>();
    /** Lists the user's folders offered on the variant screens (never on the JavaFX thread); created when needed. */
    private java.util.concurrent.ExecutorService folderLister;
    /** The games' data of the profile (ADR-0014), or null: kept in memory for each game only. */
    private net.gazeplay.core.data.GameDataStore gameData;
    /** The calibration check shown over the settings, or null. */
    private CalibrationScreen calibration;
    /** Its release in the scope of the settings screen. */
    private final Runnable calibrationRelease = this::closeCalibrationCheck;
    /** BlooBloop Studio shown over the settings, or null. */
    private MascotStudio studio;
    /** Its release in the scope of the settings screen. */
    private final Runnable studioRelease = this::closeMascotStudio;
    /** Notes of the studio's greeting: the MIDI synthesizer of the games, released with the studio. */
    private java.util.function.DoubleFunction<MascotStudio.Sound> studioSound = volume -> {
        net.gazeplay.core.session.MidiAudio audio = new net.gazeplay.core.session.MidiAudio(volume);
        return new MascotStudio.Sound(audio, audio::close);
    };
    /** Opens the videos of "Let's sing" (ADR-0017): the default browser in the application, a fake in tests. */
    private VideoBrowser videoBrowser = VideoBrowser.NONE;
    /** Downloads the pictures of the videos; null: YouTube's picture server, through the JDK's HTTP client. */
    private SingThumbnails.Fetcher thumbnailFetcher;
    /** The HTTP client created for the pictures, or null: created only once "Let's sing" is on and shown. */
    private HttpThumbnailFetcher httpFetcher;
    /** The pictures of the videos, or null: created the first time the "Let's sing" screen is shown. */
    private SingThumbnails songPictures;
    /** Starts the local player page (never on the JavaFX thread); created when needed. */
    private java.util.concurrent.ExecutorService playerStarter;
    /** Serves the page playing a video (loopback only), started with the first video. */
    private net.gazeplay.core.sing.LocalPlayerServer playerServer = new net.gazeplay.core.sing.LocalPlayerServer();
    /** Whether GazePlay's window has the focus; null: the window's own (tests give theirs). */
    private javafx.beans.value.ObservableBooleanValue focusOverride;
    private final SongLaunchGuard songGuard = new SongLaunchGuard();

    Navigator(StackPane root, AppSettings settings, BundleTranslations texts, GameCatalog catalog,
              Optional<LegacyGames> legacy, FxGazeService gaze, StatsService statistics) {
        this(root, settings, texts, catalog, legacy, gaze, statistics, LegacyRunner::launch);
    }

    /** With another way to start the 1.x games (tests). */
    Navigator(StackPane root, AppSettings settings, BundleTranslations texts, GameCatalog catalog,
              Optional<LegacyGames> legacy, FxGazeService gaze, StatsService statistics,
              LegacyRunner.Starter legacyStarter) {
        this.root = root;
        this.statistics = statistics;
        this.settings = settings;
        this.texts = texts;
        this.catalog = catalog;
        this.legacy = legacy;
        this.gaze = gaze;
        notices.setAlignment(Pos.TOP_CENTER);
        notices.setPadding(new Insets(16));
        notices.setMouseTransparent(true);
        root.getChildren().setAll(content, notices);
        legacyRunner = legacy.map(games -> new LegacyRunner(games, gaze, new LegacyScreens(), legacyStarter));
    }

    void showMenu() {
        resetScreen();
        VBox categories = new VBox(24);
        categories.setPadding(new Insets(24));
        // Every game in each of its categories, v2 and 1.x games together in the v1 order (GameSummaryComparator).
        List<MenuEntry> entries = new ArrayList<>();
        for (GameDescriptor game : shownGames()) {
            entries.add(new MenuEntry(gameTexts(game).text("game.name"), game.categories(), game.absolutePriority(),
                game.priority(), () -> thumbnail(game), () -> chooseGame(game)));
        }
        legacy.ifPresent(l -> l.catalog().games().forEach(game -> entries.add(new MenuEntry(
            LegacyCatalog.name(game, settings.game().locale()), game.categories(), game.absolutePriority(),
            game.priority(), () -> thumbnail(game), () -> startLegacyGame(game, null)))));
        entries.sort(MenuOrder.v1(MenuEntry::absolutePriority, MenuEntry::priority, MenuEntry::name));
        for (GameCategory category : GameCategory.values()) {
            List<MenuEntry> inCategory = entries.stream().filter(entry -> entry.categories().contains(category)).toList();
            if (inCategory.isEmpty()) {
                continue;
            }
            FlowPane tiles = new FlowPane(16, 16);
            tiles.getStyleClass().addAll("menu-games", "category-" + category.name());
            for (MenuEntry entry : inCategory) {
                tiles.getChildren().add(tile(entry.name(), entry.thumbnail().get(), entry.action(), true));
            }
            Label header = new Label(texts.text("category." + category.name()));
            header.getStyleClass().addAll("category-title", "category-" + category.name());
            categories.getChildren().addAll(header, tiles);
        }
        if (settings.sing().enabled()) {
            // "Let's sing" first, selected like a game (ADR-0017); absent while the profile has not turned it on.
            Node sing = tileWith(texts.text("sing.title"), SingPictures.notes(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT),
                this::showSongs, true, DwellSpec.button(settings.game().fixationLength()), TILE_WIDTH);
            sing.setId("menu-sing");
            Label header = new Label(texts.text("menu.sing.category"));
            header.getStyleClass().addAll("category-title", "category-SING");
            FlowPane singTiles = new FlowPane(16, 16, sing);
            singTiles.getStyleClass().addAll("menu-games", "category-SING");
            categories.getChildren().addAll(0, List.of(header, singTiles));
        }
        if (entries.isEmpty()) {
            // Every game hidden by the settings (HIDDEN_GAMES), or none installed.
            Label empty = new Label(texts.text(catalog.games().isEmpty() ? "menu.noGames" : "menu.allHidden"));
            empty.setId("menu-empty");
            empty.setWrapText(true);
            categories.getChildren().add(empty);
        }
        ScrollPane scroll = new ScrollPane(categories);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("menu-scroll");
        Label title = new Label(texts.text("menu.title"));
        title.getStyleClass().add("screen-title");
        Label hint = new Label(texts.text("menu.quitHint", settings.quitKey()));
        hint.getStyleClass().add("hint");
        // Caregiver screens, click only like the in-game home button: a gaze must never open them by accident.
        // With a gaze-driven cursor, whose program clicks wherever the user looks, through a confirmation.
        Node statisticsTile = caregiverTile(texts.text("menu.statistics"), this::showStatistics);
        statisticsTile.setId("menu-statistics");
        javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.HBox heading = new javafx.scene.layout.HBox(16,
            new VBox(2, HomeDecor.brand(logo()), title, hint), spacer, statisticsTile);
        if (settingsService != null) {
            Node open = caregiverTile(texts.text("settings.open"), this::showSettings);
            open.getStyleClass().add("settings-button");
            heading.getChildren().add(open);
        }
        // Leaving GazePlay: a caregiver action too (click only; confirmed with a gaze-driven cursor), so a tablet
        // without a keyboard or window frame (TD I-13 in full screen) can still be closed.
        Node quitTile = caregiverTile(texts.text("menu.quit"), texts.text("menu.quitConfirm"),
            () -> quitApplication.run());
        quitTile.setId("menu-quit");
        quitTile.getStyleClass().add("quit-button");
        heading.getChildren().add(quitTile);
        heading.setAlignment(Pos.CENTER_LEFT);
        heading.setPadding(new Insets(16, 24, 16, 24));
        // The dark header of the site: confetti behind the logo and the caregiver buttons, then the stripe.
        StackPane band = new StackPane();
        band.getStyleClass().add("menu-header");
        band.getChildren().addAll(HomeDecor.confetti(band), heading);
        Node up = scrollBar(scroll, -1);
        VBox.setMargin(up, new Insets(8, 24, 0, 24));
        VBox top = new VBox(0, band, HomeDecor.stripe(), up);
        // Bubbles behind the games, never scrolled: the games scroll over them.
        StackPane games = new StackPane(HomeDecor.bubbles(), scroll);
        BorderPane menu = new BorderPane(games, top, null, scrollBar(scroll, +1), null);
        menu.setId(MENU_ID);
        menu.getStyleClass().addAll("home-menu", HomeDecor.themeClass(settings.game().backgroundStyle()));
        content.getChildren().setAll(menu);
    }

    /** The logo of the home screen, decoded once in the background (null when the resource is missing). */
    private Image logo() {
        if (logo == null) {
            URL url = Navigator.class.getResource("gazeplay-logo.png");
            if (url == null) {
                log.warn("No logo for the home screen");
                return null;
            }
            logo = new Image(url.toExternalForm(), true);
        }
        return logo;
    }

    /** The v2 games of the home screen: those of the catalog the profile does not hide ({@code HIDDEN_GAMES}). */
    private List<GameDescriptor> shownGames() {
        return catalog.games().stream().filter(game -> !settings.hiddenGames().hides(game.id())).toList();
    }

    /** Every v2 game, by name, for the list of games to show of the settings screen. */
    private List<SettingsScreen.GameChoice> gameChoices() {
        java.text.Collator collator = java.text.Collator.getInstance(settings.game().locale());
        return catalog.games().stream()
            .map(game -> new SettingsScreen.GameChoice(game.id(), gameTexts(game).text("game.name"), thumbnail(game)))
            .sorted(java.util.Comparator.comparing(SettingsScreen.GameChoice::name, collator))
            .toList();
    }

    /** The profile's statistics (ADR-0011); closed with the screen. */
    void showStatistics() {
        resetScreen();
        StatisticsScreen screen = new StatisticsScreen(statistics, texts, catalog, settings.game().locale(),
            this::showMenu, StatisticsScreen.fileChooser(texts), settings.gazeDrivenCursor(), settings.statistics());
        screenScope.add(screen::close);
        content.getChildren().setAll(screen.view());
    }

    /** Where the games keep their data for the profile in use (ADR-0014); owned and closed by the caller. */
    void storeGameDataIn(net.gazeplay.core.data.GameDataStore store) {
        gameData = store;
    }

    /** Shows a tile opening the settings of the profile in use. */
    void enableSettings(SettingsService service) {
        settingsService = service;
    }

    /** Settings of the profile in use; saving applies them to the next game and writes them in the background. */
    void showSettings() {
        resetScreen();
        SettingsService service = settingsService;
        SettingsScreen screen = new SettingsScreen(texts, service, SettingsScreen.isMacOs(), gameChoices());
        Runnable checkCalibration = settings.gazeDrivenCursor()
            ? () -> askToConfirm(content, texts.text("menu.openConfirm", texts.text("settings.calibration.check")),
                this::showCalibrationCheck)
            : this::showCalibrationCheck;
        Runnable openStudio = settings.gazeDrivenCursor()
            ? () -> askToConfirm(content, texts.text("menu.openConfirm", texts.text("mascot.studio.title")),
                this::showMascotStudio)
            : this::showMascotStudio;
        content.getChildren().setAll(screen.view((label, action) -> tile(label, null, action, false), changes -> {
            if (changes.isEmpty()) {
                showMenu();
                return;
            }
            String tracker = settings.eyeTracker();
            boolean singing = settings.sing().enabled();
            settings = service.apply(changes, error -> Platform.runLater(
                () -> showNotice(texts.text("settings.notSaved", error.getMessage()))));
            if (singing && !settings.sing().enabled()) {
                forgetSongs();
            }
            texts = BundleTranslations.load(Navigator.class.getClassLoader(), settings.game().locale(),
                BundleTranslations.COMMON_BUNDLE);
            showMenu();
            if (!settings.eyeTracker().equals(tracker)) {
                showNotice(texts.text("settings.restartTracker"));
            }
        }, this::showMenu, checkCalibration, openStudio));
    }

    /**
     * The calibration check, over the settings screen, whose unsaved changes are kept: back (or the quit key)
     * shows it again. It measures the eye tracker in use since start-up (the pointer in mouse mode), read only.
     */
    void showCalibrationCheck() {
        if (calibration != null || settingsService == null) {
            return;
        }
        String running = settingsService.runningTracker().trim().toLowerCase(Locale.ROOT);
        boolean trackerMode = GazeSources.isAvailable(running) && !running.equals(SettingsScreen.MOUSE);
        CalibrationScreen screen = new CalibrationScreen(texts, gaze, trackerMode, CalibrationScreen.Os.current(),
            settings.game().locale(), (label, action) -> tile(label, null, action, false), this::closeCalibrationCheck);
        calibration = screen;
        // Leaving the settings screen in any way closes it too.
        screenScope.add(calibrationRelease);
        content.getChildren().add(screen.view());
        // A new screen for the pointer: a double press (or the second click of TD Control) on the button that opened
        // it must not also press the button of the check that appears under it.
        screenShownAt = System.nanoTime();
    }

    /** Back from the calibration check to the settings. */
    void closeCalibrationCheck() {
        CalibrationScreen screen = calibration;
        if (screen == null) {
            return;
        }
        calibration = null;
        screenScope.remove(calibrationRelease);
        screen.close();
        content.getChildren().remove(screen.view());
        // The settings again: a double press on "Back" must not also press "Cancel" of the settings under it (the
        // unsaved changes would be lost).
        screenShownAt = System.nanoTime();
    }

    /** The calibration check shown (tests), or null. */
    CalibrationScreen calibrationCheck() {
        return calibration;
    }

    /**
     * BlooBloop Studio (ADR-0016), over the settings screen, whose unsaved changes are kept: back (or the quit key)
     * shows them again. Its gaze tracking is read only (like the calibration check); its buttons are fixation
     * tiles; saving writes the mascot preferences of the profile at once.
     */
    void showMascotStudio() {
        if (studio != null || calibration != null || settingsService == null) {
            return;
        }
        String running = settingsService.runningTracker().trim().toLowerCase(Locale.ROOT);
        boolean trackerMode = GazeSources.isAvailable(running) && !running.equals(SettingsScreen.MOUSE);
        SettingsService service = settingsService;
        MascotStudio screen = new MascotStudio(texts, gaze, settings, trackerMode,
            studioSound.apply(settings.game().effectsVolume()), changes -> {
            settings = service.apply(changes, error -> Platform.runLater(
                () -> showNotice(texts.text("settings.notSaved", error.getMessage()))));
        }, this::closeMascotStudio);
        studio = screen;
        // Leaving the settings screen in any way closes it too.
        screenScope.add(studioRelease);
        content.getChildren().add(screen.view());
        screenShownAt = System.nanoTime();
    }

    /** Back from BlooBloop Studio to the settings. */
    void closeMascotStudio() {
        MascotStudio screen = studio;
        if (screen == null) {
            return;
        }
        studio = null;
        screenScope.remove(studioRelease);
        screen.close();
        content.getChildren().remove(screen.view());
        // A double press on "Back" must not also press "Cancel" of the settings under it.
        screenShownAt = System.nanoTime();
    }

    /** Another output for the notes of the studio (tests: never the real synthesizer). */
    void useStudioSound(java.util.function.DoubleFunction<MascotStudio.Sound> sounds) {
        studioSound = sounds;
    }

    /** BlooBloop Studio shown (tests), or null. */
    MascotStudio mascotStudio() {
        return studio;
    }

    /** A game of the menu: a v2 game or a GazePlay 1.x game. */
    private record MenuEntry(String name, List<GameCategory> categories, int absolutePriority, int priority,
                             Supplier<Image> thumbnail, Runnable action) {
    }

    void chooseGame(GameDescriptor game) {
        if (game.variants().size() == 1 && GameDescriptor.userFolderOf(game.variants().get(0)) == null) {
            startGame(game, game.variants().get(0));
            return;
        }
        List<String> groups = game.variantGroups();
        showVariants(game, groups.isEmpty() ? null : groups.get(0));
    }

    /**
     * The variants of {@code game}; when they come in groups (v1 tabs), the groups first, selectable by gaze or
     * click as the tiles, then the variants of {@code group}.
     */
    private void showVariants(GameDescriptor game, String group) {
        resetScreen();
        BundleTranslations gameTexts = gameTexts(game);
        FlowPane choices = new FlowPane(16, 16);
        choices.setPadding(new Insets(24));
        choices.setAlignment(Pos.CENTER);
        for (Enum<?> variant : game.variantsOf(group)) {
            String folder = GameDescriptor.userFolderOf(variant);
            if (folder != null) {
                choices.getChildren().add(userFolderTiles(game, variant, folder));
                continue;
            }
            String key = "variant." + variant.name();
            String label = gameTexts.has(key) ? gameTexts.text(key) : variant.name().toLowerCase(Locale.ROOT);
            choices.getChildren().add(tile(label, null, () -> startGame(game, variant), true));
        }
        Node back = tile(texts.text("variant.back"), null, this::showMenu, true);
        back.getStyleClass().add("variant-back");
        if (game.variantsOf(group).stream().anyMatch(variant -> GameDescriptor.userFolderOf(variant) != null)) {
            // First: the folder tiles arrive later and must not push it under a still gaze.
            choices.getChildren().add(0, back);
        } else {
            choices.getChildren().add(back);
        }
        Label title = new Label(gameTexts.text("game.name") + " — " + gameTexts.text("variant.title"));
        title.getStyleClass().add("screen-title");
        VBox top = new VBox(16, title);
        if (game.variantsOf(group).stream().anyMatch(GameDescriptor::takesNumber)) {
            game.variantNumber().ifPresent(number -> top.getChildren().add(numberChooser(game, number, gameTexts)));
        }
        top.setPadding(new Insets(24));
        List<String> groups = game.variantGroups();
        if (groups.size() > 1) {
            FlowPane tabs = new FlowPane(16, 16);
            tabs.setAlignment(Pos.CENTER);
            tabs.getStyleClass().add("variant-groups");
            for (String other : groups) {
                String key = "group." + other;
                String label = gameTexts.has(key) ? gameTexts.text(key) : other.toLowerCase(Locale.ROOT);
                tabs.getChildren().add(other.equals(group) ? selectedGroup(label)
                    : tile(label, null, () -> showVariants(game, other), true));
            }
            top.getChildren().add(tabs);
        }
        BorderPane screen = new BorderPane(choices, top, null, null, null);
        content.getChildren().setAll(screen);
    }

    /**
     * The number the variants take (v1 trainSwitches: number of trains, a text field in v1): its label, a "−" tile,
     * the value and a "+" tile. The tiles step by one, by click or by gaze; a gaze held on a tile keeps stepping, one
     * step per fixation. The value is kept for the run of the application (play again, back to the variants).
     */
    private Node numberChooser(GameDescriptor game, net.gazeplay.sdk.VariantNumber number,
                               BundleTranslations gameTexts) {
        String key = "number." + number.key();
        Label name = new Label(gameTexts.has(key) ? gameTexts.text(key) : number.key());
        name.getStyleClass().add("tile-label");
        Label value = new Label(Integer.toString(chosenNumber(game, number)));
        value.getStyleClass().addAll("screen-title", "variant-number");
        value.setMinWidth(96);
        value.setAlignment(Pos.CENTER);
        java.util.function.IntConsumer step = delta -> {
            int next = number.clamp(chosenNumber(game, number) + delta);
            variantNumbers.put(game.id(), next);
            value.setText(Integer.toString(next));
        };
        // Repeats while the gaze stays: v1 button delay, then one step per fixation.
        DwellSpec repeating = new DwellSpec(DwellSpec.V1_BUTTON_START_DELAY, settings.game().fixationLength(), true);
        Node less = tile("−", null, () -> step.accept(-1), true, repeating);
        Node more = tile("+", null, () -> step.accept(1), true, repeating);
        less.getStyleClass().add("number-less");
        more.getStyleClass().add("number-more");
        for (Node tile : List.of(less, more)) {
            if (tile instanceof javafx.scene.layout.Region region) {
                region.setPrefWidth(TILE_WIDTH / 2);
            }
        }
        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(16, name, less, value, more);
        row.setAlignment(Pos.CENTER);
        row.getStyleClass().add("variant-number-row");
        return row;
    }

    /**
     * The tiles of a variant chosen among the user's folders ({@link net.gazeplay.sdk.UserFolderVariant}): one per
     * sub-folder of {@code <files>/<folder>/}, listed in the background, added when known if the screen is still
     * shown; a message when there is none.
     */
    private Node userFolderTiles(GameDescriptor game, Enum<?> variant, String folder) {
        FlowPane tiles = new FlowPane(16, 16);
        tiles.setAlignment(Pos.CENTER);
        tiles.getStyleClass().add("variant-folders");
        java.nio.file.Path files = settings.filesDirectory();
        DefaultGameScope shownOn = screenScope;
        if (folderLister == null) {
            folderLister = java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "gazeplay-variant-folders");
                thread.setDaemon(true);
                return thread;
            });
        }
        try {
            folderLister.execute(() -> {
                List<String> names = new net.gazeplay.core.files.UserFolders(files, folder)
                    .list("", true, net.gazeplay.sdk.UserFolderVariant.MAX_FOLDERS);
                javafx.application.Platform.runLater(() -> {
                    if (shownOn != screenScope || shownOn.isClosed()) {
                        return;
                    }
                    if (names.isEmpty()) {
                        Label none = new Label(texts.text("variant.noFolder", files.resolve(folder).toString()));
                        none.getStyleClass().addAll("tile-label", "variant-no-folder");
                        none.setWrapText(true);
                        tiles.getChildren().setAll(none);
                        return;
                    }
                    for (String name : names) {
                        Node tile = tile(name, null, () -> {
                            variantFolders.put(game.id(), name);
                            startGame(game, variant);
                        }, true);
                        tile.getStyleClass().add("variant-folder");
                        tiles.getChildren().add(tile);
                    }
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            log.debug("Folders not listed: the application is closing");
        }
        return tiles;
    }

    /** The folder chosen for {@code game} in this run (tests), if any. */
    Optional<String> chosenFolder(GameDescriptor game) {
        return Optional.ofNullable(variantFolders.get(game.id()));
    }

    /** The number chosen for {@code game} in this run, or its default. */
    private int chosenNumber(GameDescriptor game, net.gazeplay.sdk.VariantNumber number) {
        return number.clamp(variantNumbers.getOrDefault(game.id(), number.defaultValue()));
    }

    /** The number chosen for {@code game} (tests), or its default. */
    int chosenNumber(GameDescriptor game) {
        return game.variantNumber().map(number -> chosenNumber(game, number)).orElseThrow();
    }

    /** The selected group of variants: shown as a tile, but neither looked at nor clicked. */
    private static Node selectedGroup(String label) {
        Label name = new Label(label);
        name.getStyleClass().add("tile-label");
        name.setWrapText(true);
        VBox tile = new VBox(8, name);
        tile.getStyleClass().addAll("tile", "selected");
        tile.setAlignment(Pos.CENTER);
        tile.setPrefWidth(TILE_WIDTH);
        return tile;
    }

    void startGame(GameDescriptor game, Enum<?> variant) {
        resetScreen();
        Pane area = new Pane();
        area.getStyleClass().add("game-area");
        // Click only: a gaze following a target into this corner must never leave the game.
        StackPane screen = new StackPane(area);
        if (settings.gazeCursor() != AppSettings.GazeCursor.KEYBOARD) {
            Node home = tile(texts.text("game.home"), null,
                settings.gazeDrivenCursor() ? () -> askToConfirm(screen, texts.text("game.leaveConfirm"), this::leaveGame)
                    : this::leaveGame, false);
            home.getStyleClass().add("home-button");
            StackPane.setAlignment(home, Pos.TOP_RIGHT);
            StackPane.setMargin(home, new Insets(12));
            screen.getChildren().add(home);
        }
        homeConfirmation.reset();
        content.getChildren().setAll(screen);
        // The game area must have its final size before the game builds itself.
        root.applyCss();
        root.layout();
        session = new GameSession(game, variant, settings.game(), settings.filesDirectory(), gaze, area, this::leaveGame,
            System.nanoTime());
        session.setOnRoundEnd(() -> roundEnded(game, variant));
        session.setQuitKey(GazePlayApplication.parseKey(settings.quitKey()));
        session.recordStatistics(statistics, settings.statistics().recording());
        // With a gaze-driven cursor, clicks are the player's fixations: the caregiver's click actions ignore them.
        session.setClicksIgnored(settings.gazeDrivenCursor());
        if (gameData != null) {
            session.storeGameDataIn(gameData);
        }
        if (GameDescriptor.takesNumber(variant)) {
            session.setVariantNumber(chosenNumber(game));
        }
        if (GameDescriptor.userFolderOf(variant) != null) {
            session.setVariantFolder(variantFolders.get(game.id()));
        }
        try {
            session.start();
            // The home button above the game (absent when the quit key is the only way out).
            screen.getChildren().stream().filter(node -> node.getStyleClass().contains("home-button"))
                .toList().forEach(Node::toFront);
        } catch (RuntimeException e) {
            log.error("Game {} failed to start", game.id(), e);
            leaveGame();
            showNotice(game.id() + ": " + e.getMessage());
        }
    }

    /**
     * Starts a GazePlay 1.x game with the 1.x distribution, as 1.x started each game (its own process and
     * window, its own eye-tracker support), and waits for it on a screen without gaze targets: the gaze on
     * the 1.x window must never select anything here.
     *
     * @param variant v1 variant, or null: the 1.x game asks for it
     */
    void startLegacyGame(LegacyGame game, String variant) {
        LegacyRunner runner = legacyRunner.orElseThrow();
        if (runner.isStarting() || runner.isRunning()) {
            return;
        }
        resetScreen();
        String checkedVariant = variant;
        if (variant != null && !LegacyLaunch.isValidVariant(variant)) {
            log.warn("Ignored variant {} for the GazePlay 1.x game {}: the game asks for it", variant, game.nameCode());
            checkedVariant = null;
        }
        // The distribution is checked against its manifest before every launch (reads every file): off the
        // JavaFX thread, with a screen without gaze targets meanwhile.
        runner.start(game, checkedVariant, LegacyCatalog.name(game, settings.game().locale()));
    }

    /** The screens around a GazePlay 1.x game, all without gaze targets. */
    private final class LegacyScreens implements LegacyRunner.Screens {

        @Override
        public void starting(String name) {
            ProgressIndicator starting = new ProgressIndicator();
            starting.setMaxSize(96, 96);
            content.getChildren().setAll(new StackPane(starting));
        }

        @Override
        public void running(String name) {
            resetScreen();
            Label running = new Label(texts.text("legacy.running", name));
            running.getStyleClass().add("screen-title");
            running.setWrapText(true);
            // Click only, like the in-game home button.
            Node stop = tile(texts.text("legacy.stop"), null, Navigator.this::stopLegacyGame, false);
            VBox screen = new VBox(32, running, stop);
            screen.setAlignment(Pos.CENTER);
            screen.setPadding(new Insets(48));
            content.getChildren().setAll(screen);
        }

        @Override
        public void ended(String name, boolean failed) {
            showMenu();
            if (root.getScene() != null && root.getScene().getWindow() instanceof javafx.stage.Stage stage) {
                stage.toFront();
            }
            if (failed) {
                showNotice(texts.text("legacy.failed", name));
            }
        }
    }

    /** Application exit: ends the running GazePlay 1.x game and releases the thread that starts them. */
    void close() {
        legacyRunner.ifPresent(LegacyRunner::close);
        if (folderLister != null) {
            folderLister.shutdownNow();
        }
        if (playerStarter != null) {
            playerStarter.shutdownNow();
        }
        playerServer.close();
        if (songPictures != null) {
            songPictures.close();
        }
        if (httpFetcher != null) {
            httpFetcher.close();
        }
    }

    /** Ends the running GazePlay 1.x game, if any (the menu comes back when its process has ended). */
    void stopLegacyGame() {
        legacyRunner.ifPresent(LegacyRunner::stop);
    }

    /**
     * End of a round (v1 {@code showRoundStats}): until the statistics screen exists (phase 5), the player
     * chooses to play again (v1 "continue": a new round) or to return to the menu, by gaze or click.
     */
    private void roundEnded(GameDescriptor game, Enum<?> variant) {
        if (session != null) {
            session.close();
            session = null;
        }
        resetScreen();
        Label title = new Label(texts.text("round.title"));
        title.getStyleClass().add("screen-title");
        FlowPane choices = new FlowPane(16, 16,
            tile(texts.text("round.again"), null, () -> startGame(game, variant), true),
            tile(texts.text("round.menu"), null, this::showMenu, true));
        choices.setAlignment(Pos.CENTER);
        VBox screen = new VBox(32, title, choices);
        screen.setAlignment(Pos.CENTER);
        screen.setPadding(new Insets(48));
        content.getChildren().setAll(screen);
    }

    /**
     * "Let's sing" (ADR-0017): a large tile per video of the profile, selected by gaze or click like the games,
     * and "Back". Choosing a video opens it in the web browser. Never shown while the profile has it off.
     */
    void showSongs() {
        if (!settings.sing().enabled()) {
            showMenu();
            return;
        }
        resetScreen();
        Label title = new Label(texts.text("sing.title"));
        title.getStyleClass().add("screen-title");
        FlowPane tiles = new FlowPane(16, 16);
        tiles.setPadding(new Insets(24));
        tiles.setAlignment(Pos.CENTER);
        tiles.getStyleClass().add("sing-videos");
        List<SingVideo> videos = settings.sing().videos();
        for (SingVideo video : videos) {
            Node tile = tileWith(video.title(), songPicture(video), () -> playSong(video), true,
                DwellSpec.button(settings.game().fixationLength()), SONG_TILE_WIDTH);
            tile.getStyleClass().add("sing-video");
            tile.setId("sing-video-" + video.id());
            tiles.getChildren().add(tile);
        }
        if (videos.isEmpty()) {
            Label none = new Label(texts.text("sing.empty"));
            none.getStyleClass().addAll("tile-label", "sing-empty");
            none.setWrapText(true);
            tiles.getChildren().add(none);
        }
        Node back = tile(texts.text("variant.back"), null, this::showMenu, true);
        back.getStyleClass().add("sing-back");
        tiles.getChildren().add(back);
        ScrollPane scroll = new ScrollPane(tiles);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("menu-scroll");
        VBox.setVgrow(scroll, javafx.scene.layout.Priority.ALWAYS);
        VBox screen = new VBox(8, title, scrollBar(scroll, -1), scroll, scrollBar(scroll, +1));
        screen.setPadding(new Insets(24));
        screen.setId("sing-screen");
        content.getChildren().setAll(screen);
    }

    /**
     * The picture of {@code video}: the drawn notes, covered by its YouTube picture once read from the profile
     * folder or downloaded (in the background, only on this screen, only with "Let's sing" on). The 4:3 picture
     * fills the 16:9 box, its letterbox bands cut off.
     */
    @SuppressWarnings("FutureReturnValueIgnored") // SingThumbnails logs its failures and gives an empty result.
    private Node songPicture(SingVideo video) {
        StackPane box = SingPictures.notes(SONG_PICTURE_WIDTH, SONG_PICTURE_HEIGHT);
        box.setClip(new javafx.scene.shape.Rectangle(SONG_PICTURE_WIDTH, SONG_PICTURE_HEIGHT));
        SingThumbnails pictures = songPictures();
        if (pictures == null) {
            return box;
        }
        DefaultGameScope shownOn = screenScope;
        pictures.thumbnail(video.id()).thenAccept(file -> file.ifPresent(path -> {
            // Decoded in the background by JavaFX (fit to the width: the height is cut by the clip).
            Image image = new Image(path.toUri().toString(), SONG_PICTURE_WIDTH, 0, true, true, true);
            Platform.runLater(() -> {
                if (shownOn != screenScope || shownOn.isClosed()) {
                    return;
                }
                ImageView view = new ImageView(image);
                view.setFitWidth(SONG_PICTURE_WIDTH);
                view.setPreserveRatio(true);
                view.getStyleClass().add("sing-thumbnail");
                box.getChildren().add(view);
            });
        }));
        return box;
    }

    /** The pictures of the videos, created the first time they are needed; null without a profile folder. */
    private SingThumbnails songPictures() {
        if (songPictures == null && settingsService != null) {
            SingThumbnails.Fetcher fetcher = thumbnailFetcher;
            if (fetcher == null) {
                httpFetcher = new HttpThumbnailFetcher();
                fetcher = httpFetcher;
            }
            songPictures = new SingThumbnails(settingsService.profile().profile().directory(), fetcher);
        }
        return songPictures;
    }

    /**
     * Opens {@code video} in the web browser, once per decision ({@link SongLaunchGuard}), and shows a screen
     * without gaze targets meanwhile: the player looks at the browser, whose window may lie over GazePlay's,
     * and the eye tracker's positions must never select a tile under it. Nothing opens while GazePlay's window
     * does not have the focus: the eye tracker does not see a browser lying over GazePlay, so a fixation "on" a
     * tile may be a look at the video. The page is served from the loopback interface
     * ({@link net.gazeplay.core.sing.LocalPlayerServer}, started in the background), then opened on the JavaFX
     * thread (the browser call of GTK must stay on it).
     */
    private void playSong(SingVideo video) {
        if (!settings.sing().enabled() || !windowFocused() || !songGuard.tryLaunch(System.nanoTime())) {
            return;
        }
        java.util.Set<String> listed = settings.sing().videos().stream().map(SingVideo::id)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
        // This server: turning "Let's sing" off closes it for good, a page asked before is never served then.
        net.gazeplay.core.sing.LocalPlayerServer server = playerServer;
        showSongPlaying(video);
        DefaultGameScope shownOn = screenScope;
        if (playerStarter == null) {
            playerStarter = java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "gazeplay-sing-start");
                thread.setDaemon(true);
                return thread;
            });
        }
        try {
            playerStarter.execute(() -> {
                java.net.URI page;
                try {
                    page = server.pageFor(video.id(), listed);
                } catch (java.io.IOException | RuntimeException e) {
                    // Never the video's identifier in the log: what the player watches is personal.
                    log.warn("Player page not served: {}", e.getClass().getSimpleName());
                    Platform.runLater(() -> {
                        if (settings.sing().enabled() && !server.isClosed()) {
                            songNotOpened(shownOn);
                        }
                    });
                    return;
                }
                Platform.runLater(() -> {
                    if (shownOn != screenScope || shownOn.isClosed() || !settings.sing().enabled()
                        || server.isClosed()) {
                        return; // left or turned off meanwhile: nothing opens
                    }
                    try {
                        videoBrowser.open(page);
                        log.info("Opening of a video requested");
                    } catch (java.io.IOException | RuntimeException e) {
                        log.warn("Video not opened: {}", e.getClass().getSimpleName());
                        songNotOpened(shownOn);
                    }
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            log.debug("Video not opened: the application is closing");
        }
    }

    /** The browser could not be started: says so, shows the songs again and lets the next choice open at once. */
    private void songNotOpened(DefaultGameScope shownOn) {
        songGuard.reset();
        showNotice(texts.text("sing.notOpened"));
        if (shownOn == screenScope && !shownOn.isClosed()) {
            showSongs();
        }
    }

    /** Whether GazePlay's window has the focus (true without a window). */
    private boolean windowFocused() {
        javafx.beans.value.ObservableBooleanValue focus = windowFocus();
        return focus == null || focus.get();
    }

    private javafx.beans.value.ObservableBooleanValue windowFocus() {
        if (focusOverride != null) {
            return focusOverride;
        }
        return root.getScene() == null || root.getScene().getWindow() == null ? null
            : root.getScene().getWindow().focusedProperty();
    }

    /**
     * While a video plays in the browser: its title, how to come back, and a click-only button back to the songs
     * (with a gaze-driven pointer, through a confirmation, like the caregiver tiles); the quit key leaves to the
     * home screen. When GazePlay's window gets the focus back (the caregiver closed the browser tab or window),
     * the songs come back by themselves, their tiles armed only once the gaze has left them.
     */
    private void showSongPlaying(SingVideo video) {
        resetScreen();
        Label playing = new Label(texts.text("sing.playing", video.title()));
        playing.getStyleClass().add("screen-title");
        playing.setWrapText(true);
        Label hint = new Label(texts.text("sing.playingHint"));
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        Node back = tile(texts.text("sing.backToList"), null, settings.gazeDrivenCursor()
            ? () -> askToConfirm(content, texts.text("sing.backConfirm"), this::showSongs) : this::showSongs, false);
        back.getStyleClass().add("sing-back-to-list");
        VBox screen = new VBox(32, playing, hint, back);
        screen.setAlignment(Pos.CENTER);
        screen.setPadding(new Insets(48));
        StackPane layer = new StackPane(screen);
        layer.setId("sing-playing");
        content.getChildren().setAll(layer);
        javafx.beans.value.ObservableBooleanValue focus = windowFocus();
        if (focus != null) {
            boolean[] left = {false};
            DefaultGameScope shownOn = screenScope;
            javafx.beans.value.ChangeListener<Boolean> listener = (observable, before, focused) -> {
                if (!focused) {
                    left[0] = true;
                } else if (left[0] && shownOn == screenScope && !shownOn.isClosed()) {
                    showSongs();
                }
            };
            focus.addListener(listener);
            screenScope.add(() -> focus.removeListener(listener));
        }
    }

    /**
     * "Let's sing" turned off: stops the player page and the downloads, and deletes the pictures kept in the
     * profile folder (in the background).
     */
    @SuppressWarnings("FutureReturnValueIgnored") // clearAndClose logs its failures.
    private void forgetSongs() {
        // Closed for good (a page asked meanwhile is refused); a new one if "Let's sing" is turned on again.
        playerServer.close();
        playerServer = new net.gazeplay.core.sing.LocalPlayerServer();
        if (httpFetcher != null) {
            httpFetcher.close();
            httpFetcher = null;
        }
        SingThumbnails pictures = songPictures;
        songPictures = null;
        if (pictures == null && settingsService != null) {
            pictures = new SingThumbnails(settingsService.profile().profile().directory(), (uri, max) -> {
                throw new java.io.IOException("Not downloading: Let's sing is off");
            });
        }
        if (pictures != null) {
            pictures.clearAndClose();
        }
    }

    /** The server of the player page (tests). */
    net.gazeplay.core.sing.LocalPlayerServer playerServer() {
        return playerServer;
    }

    /** Whether the HTTP client of the pictures exists (tests: released when "Let's sing" is turned off). */
    boolean holdsPictureClient() {
        return httpFetcher != null;
    }

    /** Another focus of GazePlay's window (tests: the focus of a window cannot be moved there). */
    void judgeFocusWith(javafx.beans.value.ObservableBooleanValue focus) {
        focusOverride = focus;
    }

    /** The browser that opens the videos of "Let's sing" (the application's default browser). */
    void openVideosWith(VideoBrowser browser) {
        videoBrowser = browser;
    }

    /** Another way to download the pictures of the videos (tests: never the network). */
    void downloadSongPicturesWith(SingThumbnails.Fetcher fetcher) {
        thumbnailFetcher = fetcher;
    }

    /** The screen shown: {@code menu}, {@code sing-screen}, {@code sing-playing}... (tests). */
    String shownScreen() {
        return content.getChildren().isEmpty() ? "" : String.valueOf(content.getChildren().get(0).getId());
    }

    /**
     * A caregiver tile of the menu (statistics, settings): click only; with a gaze-driven cursor, the click only
     * offers to open it, with a confirmation ({@link #askToConfirm}).
     */
    private Node caregiverTile(String label, Runnable open) {
        return caregiverTile(label, texts.text("menu.openConfirm", label), open);
    }

    /** A caregiver tile whose confirmation (gaze-driven cursor only) asks {@code question}. */
    private Node caregiverTile(String label, String question, Runnable action) {
        if (!settings.gazeDrivenCursor()) {
            return tile(label, null, action, false);
        }
        return tile(label, null, () -> askToConfirm(content, question, action), false);
    }

    /**
     * What the quit tile of the menu does: {@link Platform#exit()} by default, which runs the application's
     * {@code stop()} (statistics and settings written, tracker released). Replaced by tests.
     */
    void onQuit(Runnable action) {
        quitApplication = java.util.Objects.requireNonNull(action);
    }

    /**
     * Gaze-driven cursor (TD Control, Eye Control): the home button, or a caregiver tile of the menu, only offers
     * to act, with a confirmation at the bottom of {@code layer}, far from the button, available for
     * {@link HomeConfirmation#WINDOW}.
     */
    private void askToConfirm(StackPane layer, String question, Runnable action) {
        long now = System.nanoTime();
        if (homeConfirmation.offered(now)) {
            return;
        }
        homeConfirmation.ask(now);
        // Counted only once the pointer has come onto it: it appears far from the pointer, so a click of the
        // gaze-driving program needs a gaze that went there on purpose.
        boolean[] reached = {false};
        Node confirm = tile(question, null, () -> {
            if (reached[0] && homeConfirmation.confirm(System.nanoTime())) {
                action.run();
            }
        }, false);
        confirm.addEventHandler(MouseEvent.MOUSE_ENTERED, event -> reached[0] = true);
        confirm.getStyleClass().add("home-confirm");
        // Its own size only: a confirmation covering the screen would be pressed wherever the user looks.
        if (confirm instanceof javafx.scene.layout.Region region) {
            region.setMaxSize(javafx.scene.layout.Region.USE_PREF_SIZE, javafx.scene.layout.Region.USE_PREF_SIZE);
        }
        StackPane.setAlignment(confirm, Pos.BOTTOM_CENTER);
        StackPane.setMargin(confirm, new Insets(24));
        layer.getChildren().add(confirm);
        PauseTransition hide = new PauseTransition(Duration.millis((double) HomeConfirmation.WINDOW.toMillis()));
        Runnable dismiss = () -> {
            hide.stop();
            layer.getChildren().remove(confirm);
            homeConfirmation.reset();
        };
        hide.setOnFinished(event -> dismiss.run());
        // Owned by the screen: leaving it stops the timer, which can never dismiss a later confirmation.
        screenScope.add(dismiss);
        hide.play();
    }

    /**
     * The quit key: leaves the current game or variant screen and shows the menu. While a GazePlay 1.x game
     * starts, cancels its start (the menu comes back at once); while one runs, stops it like the stop button
     * (the menu comes back when its processes have ended).
     */
    void leaveGame() {
        if (calibration != null) {
            closeCalibrationCheck(); // back to the settings, like its back button
            return;
        }
        if (studio != null) {
            closeMascotStudio(); // back to the settings, like its back button
            return;
        }
        if (legacyRunner.map(LegacyRunner::isStarting).orElse(false)) {
            legacyRunner.get().cancelStart();
            showMenu();
            return;
        }
        if (legacyRunner.map(LegacyRunner::isRunning).orElse(false)) {
            stopLegacyGame();
            return;
        }
        if (session != null) {
            session.close();
            session = null;
            showMenu();
        } else if (!content.getChildren().isEmpty() && !isMenu()) {
            showMenu();
        }
    }

    private boolean isMenu() {
        return MENU_ID.equals(content.getChildren().get(0).getId());
    }

    /** Shows a message for a few seconds without blocking anything. */
    void showNotice(String message) {
        Label notice = new Label(message);
        notice.getStyleClass().add("notice");
        notices.getChildren().add(notice);
        PauseTransition hide = new PauseTransition(Duration.seconds(8));
        hide.setOnFinished(event -> notices.getChildren().remove(notice));
        hide.play();
    }

    /** A selectable tile: click, and gaze fixation with the v1 button timing and a gauge when {@code byGaze}. */
    private Node tile(String label, Image image, Runnable action, boolean byGaze) {
        return tile(label, image, action, byGaze, DwellSpec.button(settings.game().fixationLength()));
    }

    /** {@link #tile(String, Image, Runnable, boolean)} with the fixation {@code spec} when {@code byGaze}. */
    private Node tile(String label, Image image, Runnable action, boolean byGaze, DwellSpec spec) {
        StackPane box = null;
        if (image != null) {
            ImageView view = new ImageView(image);
            view.setFitWidth(THUMBNAIL_WIDTH);
            view.setFitHeight(THUMBNAIL_HEIGHT);
            view.setPreserveRatio(true);
            // Fixed box: a thumbnail still loading must never resize the tile and slide others under the gaze.
            box = new StackPane(view);
            box.setMinSize(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT);
            box.setPrefSize(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT);
            box.setMaxSize(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT);
        }
        return tileWith(label, box, action, byGaze, spec, TILE_WIDTH);
    }

    /**
     * A selectable tile of {@code width} with {@code picture} (a node of fixed size, or null) above its label: the
     * rules of {@link #tile(String, Image, Runnable, boolean)}.
     */
    private Node tileWith(String label, Node picture, Runnable action, boolean byGaze, DwellSpec spec, double width) {
        VBox tile = new VBox(8);
        tile.getStyleClass().add("tile");
        tile.setAlignment(Pos.CENTER);
        tile.setPrefWidth(width);
        if (picture != null) {
            tile.getChildren().add(picture);
        }
        Label name = new Label(label);
        name.getStyleClass().add("tile-label");
        name.setWrapText(true);
        tile.getChildren().add(name);
        if (byGaze) {
            ProgressBar progress = new ProgressBar(0);
            progress.setMaxWidth(Double.MAX_VALUE);
            progress.setMouseTransparent(true);
            tile.getChildren().add(progress);
            // A gaze already on the tile when the screen appears (it chose the previous screen, or followed a
            // target until the end of the game) must leave and come back: screens never chain by themselves.
            DwellRegistration dwell = gaze.registerDwellArmedAfterLeave(tile, spec, action);
            progress.progressProperty().bind(dwell.progressProperty());
            progress.visibleProperty().bind(dwell.progressProperty().greaterThan(0));
            screenScope.add(dwell::close);
            screenScope.add(progress.progressProperty()::unbind);
            screenScope.add(progress.visibleProperty()::unbind);
        }
        if (byGaze && settings.gazeDrivenCursor()) {
            // Pointer moved by the gaze through a program that also clicks after a fixation: GazePlay's own
            // fixation selects (armed only after the gaze left the tile); a click of that program after it would
            // select whatever lies under the still pointer on the next screen.
            return tile;
        }
        tile.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
            // A double press must not also select what appears under the pointer on the next screen.
            if (System.nanoTime() - screenShownAt > SCREEN_CHANGE_GUARD_NANOS) {
                action.run();
            }
        });
        return tile;
    }

    /**
     * A bar that scrolls the menu while looked at (v1 had scroll arrows reacting to hover), shown only when
     * the menu does not fit. {@code direction} is -1 (up) or +1 (down).
     */
    private Node scrollBar(ScrollPane scroll, int direction) {
        Label bar = new Label(direction < 0 ? "▲" : "▼");
        bar.getStyleClass().add("scroll-bar");
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setAlignment(Pos.CENTER);
        bar.visibleProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
            () -> scroll.getContent().getLayoutBounds().getHeight() > scroll.getViewportBounds().getHeight(),
            scroll.getContent().layoutBoundsProperty(), scroll.viewportBoundsProperty()));
        bar.managedProperty().bind(bar.visibleProperty());
        // Half a screen per step, whatever the menu length (a fixed fraction would skip rows on long menus).
        Runnable step = () -> {
            double hidden = scroll.getContent().getLayoutBounds().getHeight() - scroll.getViewportBounds().getHeight();
            if (hidden > 0) {
                double delta = 0.5 * scroll.getViewportBounds().getHeight() / hidden;
                scroll.setVvalue(Math.clamp(scroll.getVvalue() + direction * delta, 0, 1));
            }
        };
        // Repeats while the gaze stays on the bar: one step per 400 ms after a 300 ms start delay.
        DwellRegistration dwell = gaze.registerDwell(bar,
            new DwellSpec(DwellSpec.V1_BUTTON_START_DELAY, java.time.Duration.ofMillis(400), true), step);
        screenScope.add(dwell::close);
        // A hidden bar keeps its bounds: disabled so that it does not react to the gaze.
        bar.disableProperty().bind(bar.visibleProperty().not());
        screenScope.add(bar.disableProperty()::unbind);
        bar.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> step.run());
        return bar;
    }

    /** Whether a v2 game session is open (tests). */
    boolean inGame() {
        return session != null;
    }

    /** Leaves the current screen: closes its scope and, whatever the screen, any v2 game session still open. */
    private void resetScreen() {
        if (session != null) {
            session.close();
            session = null;
        }
        screenScope.close();
        screenScope = new DefaultGameScope();
        screenShownAt = System.nanoTime();
    }

    private BundleTranslations gameTexts(GameDescriptor game) {
        return BundleTranslations.forGame(game.type().getClassLoader(), settings.game().locale(),
            game.resourceRoots());
    }

    private Image thumbnail(GameDescriptor game) {
        ClassLoader loader = game.type().getClassLoader();
        return game.resourceRoots().stream()
            .flatMap(root -> Stream.of(root + "thumbnail.jpg", root + "thumbnail.png"))
            .map(loader::getResource)
            .filter(java.util.Objects::nonNull)
            .findFirst()
            .map(URL::toExternalForm)
            .map(this::thumbnail)
            .orElse(null);
    }

    private Image thumbnail(LegacyGame game) {
        try {
            return thumbnail(legacy.orElseThrow().installation().resource(game.thumbnail()).toExternalForm());
        } catch (IllegalArgumentException e) {
            log.warn("No thumbnail for {}", game.nameCode(), e);
            return null;
        }
    }

    /** Decoded at tile size in the background, once per run; the tile's thumbnail box never changes size. */
    private Image thumbnail(String url) {
        return thumbnails.computeIfAbsent(url, u -> new Image(u, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT, true, true, true));
    }
}
