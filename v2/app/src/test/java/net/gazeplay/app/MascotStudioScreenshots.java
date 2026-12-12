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
import net.gazeplay.sdk.mascot.Emotion;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Screenshots of BlooBloop Studio for the review (not a test of behaviour): run on a nested display only, with
 * {@code GAZEPLAY_SCREENSHOTS=<folder>} and {@code DISPLAY} set; each state is captured with ImageMagick
 * ({@code import -window root}). Skipped otherwise.
 */
@Tag("fx")
@EnabledIfEnvironmentVariable(named = "GAZEPLAY_SCREENSHOTS", matches = ".+")
class MascotStudioScreenshots {

    @TempDir
    Path temp;

    @Test
    void captures() throws Exception {
        Path out = Path.of(System.getenv("GAZEPLAY_SCREENSHOTS"));
        Files.createDirectories(out);
        StatsService statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        SettingsService service = new SettingsService(ProfileSettings.load(Profiles.defaultProfile(temp),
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
            Scene scene = new Scene(root, 1600, 1000);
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
            navigator[0].showSettings();
            root.applyCss();
            root.layout();
            ((Button) root.lookup("#settings-mascot-studio")).fire();
            return service2;
        });
        MascotStudio studio = FxToolkit.call(navigator[0]::mascotStudio);
        shot(out, "01-emotions-happy-mangue-sombre", studio, s -> { });
        shot(out, "02-emotions-love", studio, s -> s.mascot().setEmotion(Emotion.LOVE));
        shot(out, "03-couleurs-ocean-curious", studio, s -> {
            s.mascot().setEmotion(Emotion.CURIOUS);
            s.showSection(MascotStudio.Section.COLOURS);
            s.view().lookup("#mascot-colour-OCEAN").fireEvent(press());
        });
        shot(out, "04-affichage-clair-grand-contraste-halo", studio, s -> {
            s.showSection(MascotStudio.Section.DISPLAY);
            for (String id : new String[] {"mascot-backdrop", "mascot-size-larger", "mascot-size-larger",
                "mascot-high-contrast", "mascot-halo"}) {
                s.view().lookup("#" + id).fireEvent(press());
            }
            s.mascot().setEmotion(Emotion.SURPRISED);
        });
        shot(out, "05-animations-petit-neige-mischievous", studio, s -> {
            for (String id : new String[] {"mascot-size-smaller", "mascot-size-smaller", "mascot-size-smaller",
                "mascot-size-smaller"}) {
                s.view().lookup("#" + id).fireEvent(press());
            }
            s.showSection(MascotStudio.Section.COLOURS);
            s.view().lookup("#mascot-colour-SNOW").fireEvent(press());
            s.showSection(MascotStudio.Section.ANIMATIONS);
            s.mascot().setEmotion(Emotion.MISCHIEVOUS);
        });
        shot(out, "06-regard-sad-framboise", studio, s -> {
            s.showSection(MascotStudio.Section.COLOURS);
            s.view().lookup("#mascot-colour-RASPBERRY").fireEvent(press());
            s.showSection(MascotStudio.Section.GAZE);
            s.mascot().setEmotion(Emotion.SAD);
        });
        shot(out, "07-animation-en-cours-sombre-couleur-libre", studio, s -> {
            s.showSection(MascotStudio.Section.DISPLAY);
            s.view().lookup("#mascot-backdrop").fireEvent(press());
            s.view().lookup("#mascot-size-larger").fireEvent(press());
            s.view().lookup("#mascot-size-larger").fireEvent(press());
            s.showSection(MascotStudio.Section.COLOURS);
            s.view().lookup("#mascot-hue-plus").fireEvent(press());
            s.view().lookup("#mascot-hue-plus").fireEvent(press());
            s.mascot().setEmotion(Emotion.ENCOURAGING);
            s.mascot().play(net.gazeplay.sdk.mascot.MascotAnimation.WAVE);
        }, 450);
        shot(out, "08-salutation-bonjour-alex", studio, s -> {
            s.showSection(MascotStudio.Section.COLOURS);
            s.view().lookup("#mascot-initial-palette").fireEvent(press());
            s.showSection(MascotStudio.Section.DISPLAY);
            s.view().lookup("#mascot-size-smaller").fireEvent(press());
            s.mascot().setEmotion(Emotion.HAPPY);
            s.showSection(MascotStudio.Section.GREETING);
            ((javafx.scene.control.TextField) s.view().lookup("#mascot-greet-name")).setText("Alex");
            s.greet();
        }, 420);
        FxToolkit.run(() -> {
            navigator[0].close();
            gaze.close();
            stage[0].close();
        });
        service.close();
        statistics.close();
    }

    private static javafx.scene.input.MouseEvent press() {
        return new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_PRESSED, 1, 1, 1, 1,
            javafx.scene.input.MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, false, false,
            false, null);
    }

    private static void shot(Path out, String name, MascotStudio studio, Consumer<MascotStudio> change)
        throws Exception {
        shot(out, name, studio, change, 900);
    }

    /** @param wait after the change: cross-fade, performance counter, or the middle of an animation */
    private static void shot(Path out, String name, MascotStudio studio, Consumer<MascotStudio> change, long wait)
        throws Exception {
        Thread.sleep(500); // the press guard of the screen
        FxToolkit.run(() -> change.accept(studio));
        Thread.sleep(wait);
        Process process = new ProcessBuilder("import", "-window", "root", "-display",
            System.getenv().getOrDefault("DISPLAY", ":78"), out.resolve(name + ".png").toString())
            .inheritIO().start();
        process.waitFor();
    }
}
