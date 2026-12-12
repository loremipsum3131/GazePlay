package net.gazeplay.app;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.ProfileSettings;
import net.gazeplay.core.settings.Profiles;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/**
 * Screenshots of the home screen (light and dark, 1920 x 1080 and 1366 x 768) and of BlooBloop Studio in 1024 x 768
 * for the review (not a test of behaviour): run on a nested display of at least 1920 x 1080 only, with
 * {@code GAZEPLAY_SCREENSHOTS=<folder>} and {@code DISPLAY} set; captured with ImageMagick. Skipped otherwise.
 */
@Tag("fx")
@EnabledIfEnvironmentVariable(named = "GAZEPLAY_SCREENSHOTS", matches = ".+")
class HomeScreenshots {

    @TempDir
    Path temp;

    @Test
    void captures() throws Exception {
        Path out = Path.of(System.getenv("GAZEPLAY_SCREENSHOTS"));
        Files.createDirectories(out);
        // The first window of the run is not drawn in time on a nested display: a throwaway one first.
        screen(out, "warm-up", "DARK", 1920, 1080, false);
        Files.deleteIfExists(out.resolve("warm-up.png"));
        for (String style : new String[] {"LIGHT", "DARK"}) {
            for (int[] size : new int[][] {{1920, 1080}, {1366, 768}}) {
                String name = "accueil-" + (style.equals("LIGHT") ? "clair" : "sombre") + "-" + size[0] + "x" + size[1];
                screen(out, name, style, size[0], size[1], false);
            }
        }
        screen(out, "studio-1024x768", "DARK", 1024, 768, true);
    }

    private void screen(Path out, String name, String style, int width, int height, boolean studio)
        throws Exception {
        Path home = temp.resolve(name);
        Path file = Profiles.defaultProfile(home).settingsFile();
        Files.createDirectories(file.getParent());
        Files.writeString(file, "LANGUAGE=fra\nBACKGROUND_STYLE=" + style + "\nSING_ENABLED=true\n");
        StatsService statistics = new StatsService(new StatsDirectory(home.resolve("GazePlay/statistics")));
        SettingsService service = new SettingsService(ProfileSettings.load(Profiles.defaultProfile(home),
            Locale.FRENCH), null, "mouse_control");
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.FRENCH,
            BundleTranslations.COMMON_BUNDLE);
        Stage[] stage = new Stage[1];
        Navigator[] navigator = new Navigator[1];
        FxGazeService gaze = FxToolkit.call(() -> {
            StackPane root = new StackPane();
            root.getStyleClass().add("gazeplay-root");
            stage[0] = new Stage();
            stage[0].setX(0);
            stage[0].setY(0);
            Scene scene = new Scene(root, width, height);
            scene.getStylesheets().add(getClass().getResource("/net/gazeplay/app/gazeplay.css").toExternalForm());
            stage[0].setScene(scene);
            stage[0].show();
            FxGazeService service2 = new FxGazeService(Optional.empty());
            service2.start();
            navigator[0] = new Navigator(root, service.settings(), texts,
                GameCatalog.discover(getClass().getClassLoader()), Optional.empty(), service2, statistics);
            navigator[0].enableSettings(service);
            navigator[0].useStudioSound(volume -> new MascotStudio.Sound(new net.gazeplay.sdk.Audio() {
                @Override
                public void play(String path) {
                    // Silent screenshots.
                }

                @Override
                public void note(int program, int key) {
                    // Silent screenshots.
                }

                @Override
                public void pauseBackgroundMusic() {
                    // Silent screenshots.
                }
            }, () -> { }));
            if (studio) {
                navigator[0].showSettings();
                root.applyCss();
                root.layout();
                ((Button) root.lookup("#settings-mascot-studio")).fire();
            } else {
                navigator[0].showMenu();
            }
            return service2;
        });
        Thread.sleep(4000); // thumbnails and logo decoded in the background, first frame drawn
        Process process = new ProcessBuilder("import", "-window", "root", "-crop", width + "x" + height + "+0+0",
            "-display", System.getenv().getOrDefault("DISPLAY", ":78"), out.resolve(name + ".png").toString())
            .inheritIO().start();
        process.waitFor();
        FxToolkit.run(() -> {
            navigator[0].close();
            gaze.close();
            stage[0].close();
        });
        service.close();
        statistics.close();
    }
}
