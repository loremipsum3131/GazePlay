package net.gazeplay.app;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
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
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The look of the home screen: the GazePlay logo and "Rebond", confetti, stripe and bubbles are decoration only
 * (transparent to the mouse, never in front of a tile), the style of the profile is followed, and the game tiles
 * keep their size.
 */
@Tag("fx")
class NavigatorHomeLookTest {

    @TempDir
    Path temp;

    private Stage stage;
    private StackPane root;
    private FxGazeService gaze;
    private StatsService statistics;
    private Navigator navigator;

    @BeforeEach
    void open() {
        statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        FxToolkit.run(() -> {
            root = new StackPane();
            root.getStyleClass().add("gazeplay-root");
            stage = new Stage();
            Scene scene = new Scene(root, 1366, 768);
            scene.getStylesheets().add(getClass().getResource("/net/gazeplay/app/gazeplay.css").toExternalForm());
            stage.setScene(scene);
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

    private void showMenu(BackgroundStyle style) {
        Settings game = new Settings(Duration.ofSeconds(2), 1, 0.25, 0.25, true, style, 100, Locale.FRENCH);
        AppSettings settings = new AppSettings(game, "mouse", "Q", temp.resolve("files"), AppSettings.GazeCursor.OFF,
            StatsPolicy.DEFAULT, HiddenGames.NONE);
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.FRENCH,
            BundleTranslations.COMMON_BUNDLE);
        FxToolkit.run(() -> {
            if (navigator != null) {
                navigator.close();
            }
            navigator = new Navigator(root, settings, texts, GameCatalog.discover(getClass().getClassLoader()),
                gaze, statistics);
            navigator.showMenu();
            root.applyCss();
            root.layout();
        });
    }

    @Test
    void theLogoAndTheDecorationAreShownButNeverPicked() throws Exception {
        showMenu(BackgroundStyle.DARK);
        ImageView logo = (ImageView) lookup("#menu-logo");
        assertThat(logo).as("the GazePlay logo").isNotNull();
        waitFor("the logo decoded", () -> logo.getImage().getProgress() >= 1);
        assertThat(FxToolkit.call(() -> logo.getImage().isError())).isFalse();
        assertThat(FxToolkit.call(() -> logo.getBoundsInParent().getHeight())).isEqualTo(HomeDecor.LOGO_HEIGHT);
        for (String id : List.of("#menu-brand", "#menu-logo", "#menu-rebond", "#menu-confetti", "#menu-stripe",
            "#menu-bubbles")) {
            Node node = lookup(id);
            assertThat(node).as(id).isNotNull();
            assertThat(FxToolkit.call(node::isMouseTransparent)).as(id + " transparent to the mouse").isTrue();
        }
        assertThat(FxToolkit.call(() -> root.lookup("#menu").getStyleClass())).contains("home-menu", "home-dark");
        // Under the games, never in front of them (a decoration on top would hide a tile from the pointer).
        Node bubbles = lookup("#menu-bubbles");
        assertThat(FxToolkit.call(() -> bubbles.getParent().getChildrenUnmodifiable().indexOf(bubbles))).isZero();
    }

    @Test
    void theLightStyleOfTheProfileIsFollowedAndTheTilesKeepTheirSize() {
        showMenu(BackgroundStyle.LIGHT);
        assertThat(FxToolkit.call(() -> root.lookup("#menu").getStyleClass())).contains("home-light")
            .doesNotContain("home-dark");
        List<Double> widths = FxToolkit.call(() -> root.lookupAll(".menu-games .tile").stream()
            .map(tile -> ((Region) tile).getWidth()).toList());
        assertThat(widths).isNotEmpty().allSatisfy(width -> assertThat(width).isGreaterThanOrEqualTo(280));
        // Each category has its colour: the title and the tiles carry its class.
        assertThat(FxToolkit.call(() -> root.lookupAll(".category-title").stream()
            .allMatch(title -> title.getStyleClass().stream().anyMatch(c -> c.startsWith("category-")
                && !c.equals("category-title"))))).isTrue();
    }

    private Node lookup(String selector) {
        return FxToolkit.call(() -> root.lookup(selector));
    }

    private static void waitFor(String what, BooleanSupplier condition) throws InterruptedException {
        // Generous: the logo decodes in the background, slowly on a loaded CI runner.
        long end = System.nanoTime() + 20_000_000_000L;
        while (!FxToolkit.call(condition::getAsBoolean)) {
            assertThat(System.nanoTime()).as("waiting for " + what).isLessThan(end);
            Thread.sleep(20);
        }
    }
}
