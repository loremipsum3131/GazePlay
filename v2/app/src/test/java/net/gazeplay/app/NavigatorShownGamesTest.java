package net.gazeplay.app;

import javafx.scene.Scene;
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
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** The home screen leaves out the games hidden by the profile ({@code HIDDEN_GAMES}). */
@Tag("fx")
class NavigatorShownGamesTest {

    @TempDir
    Path temp;

    private Stage stage;
    private StackPane root;
    private FxGazeService gaze;
    private StatsService statistics;
    private Navigator navigator;
    private GameCatalog catalog;

    @BeforeEach
    void open() {
        statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        catalog = GameCatalog.discover(getClass().getClassLoader());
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

    /** The number of game tiles of the home screen shown with {@code hidden}. */
    private int menuTiles(HiddenGames hidden) {
        AppSettings settings = new AppSettings(Settings.defaults(), "mouse", "Q", temp.resolve("files"),
            AppSettings.GazeCursor.OFF, StatsPolicy.DEFAULT, hidden);
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.ENGLISH,
            BundleTranslations.COMMON_BUNDLE);
        return FxToolkit.call(() -> {
            if (navigator != null) {
                navigator.close();
            }
            navigator = new Navigator(root, settings, texts, catalog, Optional.empty(), gaze, statistics);
            navigator.showMenu();
            // The scroll pane's content joins the scene graph with its skin.
            root.applyCss();
            root.layout();
            // Game tiles are selected by gaze and show its progress; the caregiver tiles (statistics) do not.
            return root.lookupAll(".progress-bar").size();
        });
    }

    @Test
    void hiddenGamesAreLeftOutOfEveryCategory() {
        GameDescriptor bubbles = catalog.find("bubbles").orElseThrow();
        int all = menuTiles(HiddenGames.NONE);
        assertThat(all).isPositive();

        assertThat(menuTiles(HiddenGames.of(List.of("bubbles", "not-installed"))))
            .isEqualTo(all - bubbles.categories().size());
        assertThat(FxToolkit.call(() -> root.lookup("#menu-empty"))).isNull();
    }

    @Test
    void everyGameHiddenSaysSo() {
        menuTiles(HiddenGames.of(catalog.games().stream().map(GameDescriptor::id).toList()));
        assertThat(FxToolkit.call(() -> root.lookup("#menu-empty"))).isNotNull();
        assertThat(FxToolkit.call(() -> root.lookupAll(".category-title"))).isEmpty();
    }
}
