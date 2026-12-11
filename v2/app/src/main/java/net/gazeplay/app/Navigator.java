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
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.session.DefaultGameScope;
import net.gazeplay.core.session.GameSession;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.legacy.LegacyCatalog;
import net.gazeplay.legacy.LegacyGame;
import net.gazeplay.legacy.LegacyLaunch;
import net.gazeplay.legacy.LegacyProcessTree;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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
    private LegacyProcessTree legacyGame;
    /** Checks the 1.x distribution and starts its games, off the JavaFX thread (released by {@link #close}). */
    private final ExecutorService legacyStarter = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "gazeplay-legacy-start");
        thread.setDaemon(true);
        return thread;
    });
    private boolean legacyStarting;
    /** Set on the JavaFX thread by {@link #close}, read by {@link #legacyStarter}. */
    private volatile boolean closed;
    private final HomeConfirmation homeConfirmation = new HomeConfirmation();
    private final StackPane content = new StackPane();
    private final VBox notices = new VBox(8);
    private long screenShownAt;
    private DefaultGameScope screenScope = new DefaultGameScope();
    private GameSession session;

    Navigator(StackPane root, AppSettings settings, BundleTranslations texts, GameCatalog catalog,
              Optional<LegacyGames> legacy, FxGazeService gaze, StatsService statistics) {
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
        // First check of the 1.x distribution while the menu is shown (a few seconds): the launch of a 1.x game
        // then reads again only the files that changed since.
        legacy.ifPresent(games -> legacyStarter.execute(() -> games.installation().verify()));
    }

    void showMenu() {
        resetScreen();
        VBox categories = new VBox(24);
        categories.setPadding(new Insets(24));
        // Every game in each of its categories, v2 and 1.x games together in the v1 order (GameSummaryComparator).
        List<MenuEntry> entries = new ArrayList<>();
        for (GameDescriptor game : catalog.games()) {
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
            for (MenuEntry entry : inCategory) {
                tiles.getChildren().add(tile(entry.name(), entry.thumbnail().get(), entry.action(), true));
            }
            Label header = new Label(texts.text("category." + category.name()));
            header.getStyleClass().add("category-title");
            categories.getChildren().addAll(header, tiles);
        }
        if (catalog.games().isEmpty() && legacy.map(l -> l.catalog().games().isEmpty()).orElse(true)) {
            categories.getChildren().add(new Label(texts.text("menu.noGames")));
        }
        ScrollPane scroll = new ScrollPane(categories);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("menu-scroll");
        Label title = new Label(texts.text("menu.title"));
        title.getStyleClass().add("screen-title");
        Label hint = new Label(texts.text("menu.quitHint", settings.quitKey()));
        hint.getStyleClass().add("hint");
        // Caregiver screens, click only like the in-game home button: a gaze must never open them by accident.
        Node statisticsTile = tile(texts.text("menu.statistics"), null, this::showStatistics, false);
        statisticsTile.setId("menu-statistics");
        javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.HBox heading = new javafx.scene.layout.HBox(16, new VBox(4, title, hint), spacer,
            statisticsTile);
        if (settingsService != null) {
            Node open = tile(texts.text("settings.open"), null, this::showSettings, false);
            open.getStyleClass().add("settings-button");
            heading.getChildren().add(open);
        }
        heading.setAlignment(Pos.CENTER_LEFT);
        VBox top = new VBox(4, heading, scrollBar(scroll, -1));
        top.setPadding(new Insets(24, 24, 0, 24));
        BorderPane menu = new BorderPane(scroll, top, null, scrollBar(scroll, +1), null);
        content.getChildren().setAll(menu);
    }

    /** The profile's statistics (ADR-0011); closed with the screen. */
    void showStatistics() {
        resetScreen();
        StatisticsScreen screen = new StatisticsScreen(statistics, texts, catalog, settings.game().locale(),
            this::showMenu, StatisticsScreen.fileChooser(texts));
        screenScope.add(screen::close);
        content.getChildren().setAll(screen.view());
    }

    /** Shows a tile opening the settings of the profile in use. */
    void enableSettings(SettingsService service) {
        settingsService = service;
    }

    /** Settings of the profile in use; saving applies them to the next game and writes them in the background. */
    private void showSettings() {
        resetScreen();
        SettingsService service = settingsService;
        SettingsScreen screen = new SettingsScreen(texts, service, SettingsScreen.isMacOs());
        content.getChildren().setAll(screen.view((label, action) -> tile(label, null, action, false), changes -> {
            if (changes.isEmpty()) {
                showMenu();
                return;
            }
            String tracker = settings.eyeTracker();
            settings = service.apply(changes, error -> Platform.runLater(
                () -> showNotice(texts.text("settings.notSaved", error.getMessage()))));
            texts = BundleTranslations.load(Navigator.class.getClassLoader(), settings.game().locale(),
                BundleTranslations.COMMON_BUNDLE);
            showMenu();
            if (!settings.eyeTracker().equals(tracker)) {
                showNotice(texts.text("settings.restartTracker"));
            }
        }, this::showMenu));
    }

    /** A game of the menu: a v2 game or a GazePlay 1.x game. */
    private record MenuEntry(String name, List<GameCategory> categories, int absolutePriority, int priority,
                             Supplier<Image> thumbnail, Runnable action) {
    }

    private void chooseGame(GameDescriptor game) {
        if (game.variants().size() == 1) {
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
            String key = "variant." + variant.name();
            String label = gameTexts.has(key) ? gameTexts.text(key) : variant.name().toLowerCase(Locale.ROOT);
            choices.getChildren().add(tile(label, null, () -> startGame(game, variant), true));
        }
        choices.getChildren().add(tile(texts.text("variant.back"), null, this::showMenu, true));
        Label title = new Label(gameTexts.text("game.name") + " — " + gameTexts.text("variant.title"));
        title.getStyleClass().add("screen-title");
        VBox top = new VBox(16, title);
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
                settings.gazeDrivenCursor() ? () -> askToLeave(screen) : this::leaveGame, false);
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
        session.recordStatistics(statistics);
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
        if (legacyStarting || legacyGame != null) {
            return;
        }
        LegacyGames games = legacy.orElseThrow();
        resetScreen();
        String name = LegacyCatalog.name(game, settings.game().locale());
        String checkedVariant = variant;
        if (variant != null && !LegacyLaunch.isValidVariant(variant)) {
            log.warn("Ignored variant {} for the GazePlay 1.x game {}: the game asks for it", variant, game.nameCode());
            checkedVariant = null;
        }
        // The distribution is checked against its manifest before every launch (reads every file): off the
        // JavaFX thread, with a screen without gaze targets meanwhile.
        legacyStarting = true;
        ProgressIndicator starting = new ProgressIndicator();
        starting.setMaxSize(96, 96);
        content.getChildren().setAll(new StackPane(starting));
        Path userHome = Path.of(System.getProperty("user.home"));
        String launchVariant = checkedVariant;
        legacyStarter.execute(() -> {
            Process process = null;
            Exception failure = null;
            try {
                // Full screen (no --width/--height): the 1.x variant dialog is cut in a reduced window.
                List<String> command = LegacyLaunch.command(games.installation(), game, launchVariant, games.user(),
                    userHome, 0, 0);
                if (closed) {
                    return;
                }
                process = LegacyLaunch.start(games.installation(), command, userHome);
                if (closed) {
                    // Exit during the start: the JavaFX thread may already be gone.
                    process.destroy();
                    return;
                }
            } catch (IOException | RuntimeException e) {
                failure = e;
            }
            Process started = process;
            Exception error = failure;
            Platform.runLater(() -> legacyGameStarted(games, game, name, started, error));
        });
    }

    private void legacyGameStarted(LegacyGames games, LegacyGame game, String name, Process started,
                                   Exception failure) {
        legacyStarting = false;
        if (closed) {
            if (started != null) {
                started.destroy();
            }
            return;
        }
        if (started == null) {
            log.error("Cannot start the GazePlay 1.x game {}", game.nameCode(), failure);
            showMenu();
            showNotice(texts.text("legacy.failed", name));
            return;
        }
        log.info("GazePlay 1.x game {} started (pid {})", game.nameCode(), started.pid());
        // The 1.x variant dialog starts the game in another process: the whole tree is followed.
        LegacyProcessTree tree = new LegacyProcessTree(started, games.installation().java(),
            code -> Platform.runLater(() -> legacyGameEnded(game, name, code)));
        legacyGame = tree;
        // In v1 only the game's process read the eye tracker: GazePlay 2 lets it go until the game ends.
        gaze.setTrackerSuspended(true);
        Label running = new Label(texts.text("legacy.running", name));
        running.getStyleClass().add("screen-title");
        running.setWrapText(true);
        // Click only, like the in-game home button.
        Node stop = tile(texts.text("legacy.stop"), null, this::stopLegacyGame, false);
        VBox screen = new VBox(32, running, stop);
        screen.setAlignment(Pos.CENTER);
        screen.setPadding(new Insets(48));
        content.getChildren().setAll(screen);
    }

    /** Application exit: ends the running GazePlay 1.x game and releases the thread that starts them. */
    void close() {
        closed = true;
        stopLegacyGame();
        legacyStarter.shutdownNow();
    }

    /** Ends the running GazePlay 1.x game, if any (the menu comes back when its process has ended). */
    void stopLegacyGame() {
        if (legacyGame != null) {
            log.info("Stopping the GazePlay 1.x game");
            legacyGame.destroy();
        }
    }

    private void legacyGameEnded(LegacyGame game, String name, int code) {
        if (legacyGame == null) {
            return;
        }
        boolean stoppedHere = legacyGame.destroyRequested();
        legacyGame.close();
        legacyGame = null;
        gaze.setTrackerSuspended(false);
        log.info("GazePlay 1.x game {} ended with code {}", game.nameCode(), code);
        showMenu();
        if (root.getScene() != null && root.getScene().getWindow() instanceof javafx.stage.Stage stage) {
            stage.toFront();
        }
        // Exit code of the first 1.x process (the variant dialog when the game asked for a variant).
        if (code != 0 && !stoppedHere) {
            showNotice(texts.text("legacy.failed", name));
        }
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
     * Gaze-driven cursor (TD Control, Eye Control): the home button only offers to leave, with a confirmation at
     * the bottom of the screen, far from its corner, available for {@link HomeConfirmation#WINDOW}.
     */
    private void askToLeave(StackPane screen) {
        long now = System.nanoTime();
        if (homeConfirmation.offered(now)) {
            return;
        }
        homeConfirmation.ask(now);
        // Counted only once the pointer has come onto it: it appears far from the pointer, so a click of the
        // gaze-driving program needs a gaze that went there on purpose.
        boolean[] reached = {false};
        Node confirm = tile(texts.text("game.leaveConfirm"), null, () -> {
            if (reached[0] && homeConfirmation.confirm(System.nanoTime())) {
                leaveGame();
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
        screen.getChildren().add(confirm);
        PauseTransition hide = new PauseTransition(Duration.millis((double) HomeConfirmation.WINDOW.toMillis()));
        Runnable dismiss = () -> {
            hide.stop();
            screen.getChildren().remove(confirm);
            homeConfirmation.reset();
        };
        hide.setOnFinished(event -> dismiss.run());
        // Owned by the game screen: leaving it stops the timer, which can never dismiss a later confirmation.
        screenScope.add(dismiss);
        hide.play();
    }

    /** Leaves the current game or variant screen and shows the menu. */
    void leaveGame() {
        if (session != null) {
            session.close();
            session = null;
            showMenu();
        } else if (!content.getChildren().isEmpty() && !isMenu()) {
            showMenu();
        }
    }

    private boolean isMenu() {
        return content.getChildren().get(0) instanceof BorderPane pane && pane.getCenter() instanceof ScrollPane;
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
        VBox tile = new VBox(8);
        tile.getStyleClass().add("tile");
        tile.setAlignment(Pos.CENTER);
        tile.setPrefWidth(TILE_WIDTH);
        if (image != null) {
            ImageView view = new ImageView(image);
            view.setFitWidth(THUMBNAIL_WIDTH);
            view.setFitHeight(THUMBNAIL_HEIGHT);
            view.setPreserveRatio(true);
            // Fixed box: a thumbnail still loading must never resize the tile and slide others under the gaze.
            StackPane box = new StackPane(view);
            box.setMinSize(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT);
            box.setPrefSize(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT);
            box.setMaxSize(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT);
            tile.getChildren().add(box);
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
            DwellRegistration dwell = gaze.registerDwellArmedAfterLeave(tile,
                DwellSpec.button(settings.game().fixationLength()), action);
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

    private void resetScreen() {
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
