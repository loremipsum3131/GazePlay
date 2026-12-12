package net.gazeplay.app;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.settings.HiddenGames;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsPolicy;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** The home screen can close GazePlay without a keyboard: a caregiver tile, confirmed with a gaze-driven cursor. */
@Tag("fx")
class NavigatorQuitTest {

    @TempDir
    Path temp;

    private Stage stage;
    private StackPane root;
    private FxGazeService gaze;
    private StatsService statistics;
    private Navigator navigator;
    private final AtomicInteger quits = new AtomicInteger();

    @BeforeEach
    void open() {
        statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        FxToolkit.run(() -> {
            root = new StackPane();
            stage = new Stage();
            stage.setScene(new Scene(root, 1280, 800));
            stage.show();
            gaze = new FxGazeService(Optional.empty());
            gaze.start();
        });
    }

    @AfterEach
    void close() {
        FxToolkit.run(() -> {
            if (navigator != null) {
                navigator.close();
            }
            gaze.close();
            stage.close();
        });
        statistics.close();
    }

    private void showMenu(AppSettings.GazeCursor cursor) {
        AppSettings settings = new AppSettings(Settings.defaults(), "mouse", "Q", temp.resolve("files"), cursor,
            StatsPolicy.DEFAULT, HiddenGames.NONE);
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.ENGLISH,
            BundleTranslations.COMMON_BUNDLE);
        GameCatalog catalog = GameCatalog.discover(getClass().getClassLoader());
        FxToolkit.run(() -> {
            navigator = new Navigator(root, settings, texts, catalog, gaze, statistics);
            navigator.onQuit(quits::incrementAndGet);
            navigator.showMenu();
            root.applyCss();
            root.layout();
        });
    }

    private void press(String selector) throws InterruptedException {
        Thread.sleep(450); // the press guard of a new screen
        FxToolkit.run(() -> {
            Node node = root.lookup(selector);
            assertThat(node).as(selector).isNotNull();
            node.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 1, 1, 1, 1, MouseButton.PRIMARY, 1, false,
                false, false, false, true, false, false, false, false, true, null));
        });
    }

    @Test
    void aClickOnTheQuitTileClosesGazePlay() throws Exception {
        showMenu(AppSettings.GazeCursor.OFF);
        assertThat(FxToolkit.call(() -> root.lookup("#menu-quit"))).isNotNull();
        press("#menu-quit");
        assertThat(quits).hasValue(1);
    }

    @Test
    void withAGazeDrivenCursorItAsksFirst() throws Exception {
        showMenu(AppSettings.GazeCursor.CONFIRM);
        press("#menu-quit");
        assertThat(quits).as("only offered").hasValue(0);
        assertThat(FxToolkit.call(() -> root.lookup(".home-confirm"))).isNotNull();
    }

    @Test
    void aGazeAloneNeverClosesIt() {
        showMenu(AppSettings.GazeCursor.OFF);
        // Caregiver tiles have no dwell: no gaze progress on the quit tile.
        assertThat(FxToolkit.call(() -> root.lookup("#menu-quit").lookup(".progress-bar"))).isNull();
    }

    /** The quit key (QUIT_KEY) in a game closes its session and shows the menu; on the menu it does nothing. */
    @Test
    void theQuitKeyLeavesAGameForTheMenu() {
        showMenu(AppSettings.GazeCursor.OFF);
        GameDescriptor game = GameCatalog.discover(getClass().getClassLoader()).find("bubbles").orElseThrow();
        FxToolkit.run(() -> navigator.startGame(game, game.variants().get(0)));
        assertThat(FxToolkit.call(navigator::inGame)).isTrue();

        FxToolkit.run(navigator::leaveGame);

        assertThat(FxToolkit.call(navigator::inGame)).isFalse();
        assertThat(FxToolkit.call(() -> root.lookup("#menu-statistics"))).as("the menu").isNotNull();
        FxToolkit.run(navigator::leaveGame);
        assertThat(FxToolkit.call(() -> root.lookup("#menu-statistics"))).as("still the menu").isNotNull();
        assertThat(quits).as("the quit key never closes GazePlay").hasValue(0);
    }

    /** Any new screen closes the game session (the game found here by its v1 name, as {@code --game} does). */
    @Test
    void anyNewScreenClosesTheGameSession() {
        showMenu(AppSettings.GazeCursor.OFF);
        GameDescriptor game = GameCatalog.discover(getClass().getClassLoader()).find("ColoredBubbles").orElseThrow();
        FxToolkit.run(() -> navigator.startGame(game, game.variants().get(0)));
        assertThat(FxToolkit.call(navigator::inGame)).isTrue();

        FxToolkit.run(navigator::showMenu);

        assertThat(FxToolkit.call(navigator::inGame)).isFalse();
    }
}
