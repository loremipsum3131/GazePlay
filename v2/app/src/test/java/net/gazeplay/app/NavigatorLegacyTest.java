package net.gazeplay.app;

import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.legacy.LegacyCatalog;
import net.gazeplay.legacy.LegacyGame;
import net.gazeplay.legacy.LegacyInstallation;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The quit key around a GazePlay 1.x game, on a real stage: the 1.x start (checking the distribution takes
 * seconds) is replaced by a start that waits for the test, then runs a harmless process.
 */
@Tag("fx")
@EnabledOnOs({OS.LINUX, OS.MAC})
class NavigatorLegacyTest {

    @TempDir
    Path temp;

    private final List<Process> processes = new CopyOnWriteArrayList<>();
    private final CountDownLatch release = new CountDownLatch(1);
    private Stage stage;
    private StackPane root;
    private FxGazeService gaze;
    private StatsService statistics;
    private Navigator navigator;
    private GameCatalog catalog;
    private LegacyGame legacyGame;

    @BeforeEach
    void open() {
        statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        catalog = GameCatalog.discover(getClass().getClassLoader());
        LegacyCatalog legacyCatalog = LegacyCatalog.load();
        legacyGame = legacyCatalog.games().get(0);
        Path home = temp.resolve("legacy");
        LegacyGames games = new LegacyGames(new LegacyInstallation(home, home.resolve("lib"),
            home.resolve("lib/gazeplay-core-1.11.9.jar"), Path.of("/bin/sleep")), legacyCatalog, null);
        LegacyRunner.Starter starter = (legacy, game, variant) -> {
            try {
                if (!release.await(30, TimeUnit.SECONDS)) {
                    throw new IOException("not released");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException(e);
            }
            Process process = new ProcessBuilder("sleep", "60").start();
            processes.add(process);
            return process;
        };
        AppSettings settings = new AppSettings(Settings.defaults(), "mouse", "Q", temp.resolve("files"));
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.ENGLISH,
            BundleTranslations.COMMON_BUNDLE);
        FxToolkit.run(() -> {
            root = new StackPane();
            stage = new Stage();
            stage.setScene(new Scene(root, 1280, 800));
            stage.show();
            gaze = new FxGazeService(Optional.empty());
            gaze.start();
            navigator = new Navigator(root, settings, texts, catalog, Optional.of(games), gaze, statistics, starter);
            navigator.showMenu();
        });
    }

    @AfterEach
    void close() {
        release.countDown();
        FxToolkit.run(() -> {
            navigator.close();
            gaze.close();
            stage.close();
        });
        processes.forEach(Process::destroyForcibly);
        statistics.close();
    }

    private boolean shows(String selector) {
        return FxToolkit.call(() -> root.lookup(selector) != null);
    }

    private static void waitFor(String what, BooleanSupplier condition) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > end) {
                throw new AssertionError("Timed out waiting for " + what);
            }
            TimeUnit.MILLISECONDS.sleep(20);
        }
    }

    /**
     * Review finding: the quit key during the start showed the menu; a v2 game chosen there was then covered by
     * the 1.x game, its session never closed. Now the start is cancelled and the late process stopped.
     */
    @Test
    void theQuitKeyCancelsAStartingGameWhoseLateProcessNeverCoversAV2Game() throws Exception {
        GameDescriptor v2Game = catalog.find("bubbles").orElseThrow();
        FxToolkit.run(() -> navigator.startLegacyGame(legacyGame, null));
        assertThat(shows(".progress-indicator")).as("starting screen").isTrue();

        FxToolkit.run(navigator::leaveGame);
        assertThat(shows("#menu-statistics")).as("back to the menu at once").isTrue();
        FxToolkit.run(() -> navigator.startGame(v2Game, v2Game.variants().get(0)));
        assertThat(FxToolkit.call(navigator::inGame)).isTrue();

        release.countDown();
        waitFor("the late 1.x process", () -> processes.size() == 1);
        waitFor("the late 1.x process stopped", () -> !processes.get(0).isAlive());
        FxToolkit.run(() -> { });

        assertThat(FxToolkit.call(navigator::inGame)).as("the v2 game goes on").isTrue();
        assertThat(shows(".game-area")).isTrue();
        assertThat(shows(".progress-indicator")).isFalse();
    }

    @Test
    void anyNewScreenClosesTheV2GameSession() {
        GameDescriptor v2Game = catalog.find("bubbles").orElseThrow();
        FxToolkit.run(() -> navigator.startGame(v2Game, v2Game.variants().get(0)));
        assertThat(FxToolkit.call(navigator::inGame)).isTrue();

        FxToolkit.run(navigator::showMenu);

        assertThat(FxToolkit.call(navigator::inGame)).isFalse();
    }

    @Test
    void theQuitKeyWhileA1xGameRunsStopsItLikeTheStopButton() throws Exception {
        release.countDown();
        FxToolkit.run(() -> navigator.startLegacyGame(legacyGame, null));
        waitFor("the 1.x game", () -> processes.size() == 1 && !shows(".progress-indicator"));
        assertThat(processes.get(0).isAlive()).isTrue();
        assertThat(shows("#menu-statistics")).as("running screen, not the menu").isFalse();

        FxToolkit.run(navigator::leaveGame);

        waitFor("the 1.x game stopped", () -> !processes.get(0).isAlive());
        waitFor("the menu", () -> shows("#menu-statistics"));
    }
}
