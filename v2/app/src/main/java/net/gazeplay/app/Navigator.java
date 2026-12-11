package net.gazeplay.app;

import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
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
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.session.GameSession;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Screens of the application: menu, variant choice, game. Nothing here depends on a particular game
 * (ADR-0004): names, variants and thumbnails come from each game's descriptor and resources.
 */
final class Navigator {

    private static final Logger log = LoggerFactory.getLogger(Navigator.class);
    private static final double TILE_WIDTH = 280;
    private static final long SCREEN_CHANGE_GUARD_NANOS = 400_000_000L;

    private final StackPane root;
    private final AppSettings settings;
    private final BundleTranslations texts;
    private final GameCatalog catalog;
    private final FxGazeService gaze;
    private final StackPane content = new StackPane();
    private final VBox notices = new VBox(8);
    private long screenShownAt;
    private GameSession session;

    Navigator(StackPane root, AppSettings settings, BundleTranslations texts, GameCatalog catalog, FxGazeService gaze) {
        this.root = root;
        this.settings = settings;
        this.texts = texts;
        this.catalog = catalog;
        this.gaze = gaze;
        notices.setAlignment(Pos.TOP_CENTER);
        notices.setPadding(new Insets(16));
        notices.setMouseTransparent(true);
        root.getChildren().setAll(content, notices);
    }

    void showMenu() {
        resetScreen();
        VBox categories = new VBox(24);
        categories.setPadding(new Insets(24));
        for (GameCategory category : GameCategory.values()) {
            List<GameDescriptor> games = catalog.games().stream().filter(g -> g.category() == category).toList();
            if (games.isEmpty()) {
                continue;
            }
            FlowPane tiles = new FlowPane(16, 16);
            for (GameDescriptor game : games) {
                tiles.getChildren().add(tile(gameTexts(game).text("game.name"), thumbnail(game),
                    () -> chooseGame(game)));
            }
            Label header = new Label(texts.text("category." + category.name()));
            header.getStyleClass().add("category-title");
            categories.getChildren().addAll(header, tiles);
        }
        if (catalog.games().isEmpty()) {
            categories.getChildren().add(new Label(texts.text("menu.noGames")));
        }
        ScrollPane scroll = new ScrollPane(categories);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("menu-scroll");
        Label title = new Label(texts.text("menu.title"));
        title.getStyleClass().add("screen-title");
        Label hint = new Label(texts.text("menu.quitHint", settings.quitKey()));
        hint.getStyleClass().add("hint");
        VBox top = new VBox(4, title, hint);
        top.setPadding(new Insets(24, 24, 0, 24));
        BorderPane menu = new BorderPane(scroll, top, null, null, null);
        content.getChildren().setAll(menu);
    }

    private void chooseGame(GameDescriptor game) {
        if (game.variants().size() == 1) {
            startGame(game, game.variants().get(0));
            return;
        }
        resetScreen();
        BundleTranslations gameTexts = gameTexts(game);
        FlowPane choices = new FlowPane(16, 16);
        choices.setPadding(new Insets(24));
        choices.setAlignment(Pos.CENTER);
        for (Enum<?> variant : game.variants()) {
            String key = "variant." + variant.name();
            String label = gameTexts.has(key) ? gameTexts.text(key) : variant.name().toLowerCase(Locale.ROOT);
            choices.getChildren().add(tile(label, null, () -> startGame(game, variant)));
        }
        choices.getChildren().add(tile(texts.text("variant.back"), null, this::showMenu));
        Label title = new Label(gameTexts.text("game.name") + " — " + texts.text("variant.title"));
        title.getStyleClass().add("screen-title");
        BorderPane screen = new BorderPane(choices, title, null, null, null);
        BorderPane.setMargin(title, new Insets(24));
        content.getChildren().setAll(screen);
    }

    void startGame(GameDescriptor game, Enum<?> variant) {
        resetScreen();
        Pane area = new Pane();
        area.getStyleClass().add("game-area");
        Node home = tile(texts.text("game.home"), null, this::leaveGame);
        home.getStyleClass().add("home-button");
        StackPane.setAlignment(home, Pos.TOP_RIGHT);
        StackPane.setMargin(home, new Insets(12));
        StackPane screen = new StackPane(area, home);
        content.getChildren().setAll(screen);
        // The game area must have its final size before the game builds itself.
        root.applyCss();
        root.layout();
        session = new GameSession(game, variant, settings.game(), gaze, area, this::leaveGame, System.nanoTime());
        try {
            session.start();
            home.toFront();
        } catch (RuntimeException e) {
            log.error("Game {} failed to start", game.id(), e);
            leaveGame();
            showNotice(game.id() + ": " + e.getMessage());
        }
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

    /**
     * A selectable tile. Like v1 (menu, variants, home button), selection is by click / press only: selecting
     * by fixation is a product decision still to take (risk of leaving a game while following a target).
     */
    private Node tile(String label, Image image, Runnable action) {
        VBox tile = new VBox(8);
        tile.getStyleClass().add("tile");
        tile.setAlignment(Pos.CENTER);
        tile.setPrefWidth(TILE_WIDTH);
        if (image != null) {
            ImageView view = new ImageView(image);
            view.setFitWidth(TILE_WIDTH - 24);
            view.setPreserveRatio(true);
            tile.getChildren().add(view);
        }
        Label name = new Label(label);
        name.getStyleClass().add("tile-label");
        name.setWrapText(true);
        tile.getChildren().add(name);
        tile.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
            // A double press must not also select what appears under the pointer on the next screen.
            if (System.nanoTime() - screenShownAt > SCREEN_CHANGE_GUARD_NANOS) {
                action.run();
            }
        });
        return tile;
    }

    private void resetScreen() {
        screenShownAt = System.nanoTime();
    }

    private BundleTranslations gameTexts(GameDescriptor game) {
        return BundleTranslations.load(game.type().getClassLoader(), settings.game().locale(),
            BundleTranslations.gameBundle(game.resourceRoot()), BundleTranslations.COMMON_BUNDLE);
    }

    private static Image thumbnail(GameDescriptor game) {
        ClassLoader loader = game.type().getClassLoader();
        return Stream.of("thumbnail.jpg", "thumbnail.png")
            .map(name -> loader.getResource(game.resourceRoot() + name))
            .filter(java.util.Objects::nonNull)
            .findFirst()
            .map(URL::toExternalForm)
            // Decoded at tile size, in the background: the menu shows at once.
            .map(url -> new Image(url, TILE_WIDTH, 0, true, true, true))
            .orElse(null);
    }
}
