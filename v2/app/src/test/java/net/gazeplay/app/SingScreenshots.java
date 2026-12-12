package net.gazeplay.app;

import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.ProfileSettings;
import net.gazeplay.core.settings.Profiles;
import net.gazeplay.core.sing.SingThumbnails;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/**
 * Screenshots of "Let's sing" for the review (not a test of behaviour): run on a nested display only, with
 * {@code GAZEPLAY_SCREENSHOTS=<folder>} and {@code DISPLAY} set, captured with ImageMagick
 * ({@code import -window root}). Skipped otherwise. Never the network: the pictures of the videos are copied
 * from {@code GAZEPLAY_SING_PICTURES=<folder>} ({@code <id>.jpg}, downloaded beforehand) into the profile, as
 * if already downloaded; without them, the drawn notes are shown.
 */
@Tag("fx")
@EnabledIfEnvironmentVariable(named = "GAZEPLAY_SCREENSHOTS", matches = ".+")
class SingScreenshots {

    @TempDir
    Path temp;

    @Test
    void captures() throws Exception {
        Path out = Path.of(System.getenv("GAZEPLAY_SCREENSHOTS"));
        Files.createDirectories(out);
        Path file = Profiles.defaultProfile(temp).settingsFile();
        Files.createDirectories(file.getParent());
        Files.writeString(file, "LANGUAGE=fra\nEYE_TRACKER=mouse_control\nSING_ENABLED=true\n");
        String pictures = System.getenv("GAZEPLAY_SING_PICTURES");
        if (pictures != null) {
            Path cache = SingThumbnails.folder(Profiles.defaultProfile(temp).directory());
            Files.createDirectories(cache);
            for (String id : new String[] {"NPYr6f9ivXs", "au6du1rItcM"}) {
                Files.copy(Path.of(pictures, id + ".jpg"), cache.resolve(id + ".jpg"));
            }
        }
        StatsService statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        SettingsService service = new SettingsService(ProfileSettings.load(Profiles.defaultProfile(temp),
            Locale.FRENCH), null, "mouse_control");
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.FRENCH,
            BundleTranslations.COMMON_BUNDLE);
        Stage[] stage = new Stage[1];
        Navigator[] navigator = new Navigator[1];
        StackPane[] root = new StackPane[1];
        FxGazeService gaze = FxToolkit.call(() -> {
            root[0] = new StackPane();
            root[0].getStyleClass().add("gazeplay-root");
            stage[0] = new Stage();
            stage[0].setX(0);
            stage[0].setY(0);
            Scene scene = new Scene(root[0], 1600, 1000);
            scene.getStylesheets().add(getClass().getResource("/net/gazeplay/app/gazeplay.css").toExternalForm());
            stage[0].setScene(scene);
            stage[0].show();
            FxGazeService pointer = new FxGazeService(Optional.empty());
            pointer.start();
            navigator[0] = new Navigator(root[0], service.settings(), texts,
                GameCatalog.discover(getClass().getClassLoader()), Optional.empty(), pointer, statistics);
            navigator[0].enableSettings(service);
            navigator[0].downloadSongPicturesWith((uri, max) -> {
                throw new IOException("No network for screenshots");
            });
            navigator[0].openVideosWith(uri -> { });
            return pointer;
        });
        // The first screen of a new window on the nested display may be captured before it is drawn.
        FxToolkit.run(() -> navigator[0].showSongs());
        Thread.sleep(1500);
        shot(out, "01-accueil-vignette-chantons", () -> navigator[0].showMenu());
        shot(out, "02-ecran-chantons-deux-videos", () -> navigator[0].showSongs());
        FxToolkit.run(() -> {
            navigator[0].showSettings();
            root[0].applyCss();
            root[0].layout();
            javafx.scene.Node section = root[0].lookup("#settings-sing");
            ((javafx.scene.control.TextField) section.lookup("#settings-sing-link")).setText("https://example.com/video");
            ((javafx.scene.control.Button) section.lookup("#settings-sing-add")).fire();
        });
        Thread.sleep(500);
        shot(out, "03-reglages-section-chantons", () -> ((javafx.scene.control.ScrollPane) root[0]
            .lookup(".settings-screen .menu-scroll")).setVvalue(1));
        FxToolkit.run(() -> {
            navigator[0].close();
            gaze.close();
            stage[0].close();
        });
        service.close();
        statistics.close();
    }

    private static void shot(Path out, String name, Runnable change) throws Exception {
        FxToolkit.run(change);
        Thread.sleep(1200);
        Process process = new ProcessBuilder("import", "-window", "root", "-display",
            System.getenv().getOrDefault("DISPLAY", ":87"), out.resolve(name + ".png").toString())
            .inheritIO().start();
        process.waitFor();
    }
}
