package net.gazeplay.app;

import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.settings.AppSettings;
import net.gazeplay.core.settings.HiddenGames;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsPolicy;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NumberedVariant;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.VariantNumber;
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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** The number taken by the variants (v1 trainSwitches: number of trains), chosen with "−" / "+" tiles. */
@Tag("fx")
class NavigatorVariantNumberTest {

    static final List<Integer> STARTED_WITH = new CopyOnWriteArrayList<>();

    /** ONE takes no number, TWO takes 1..5 (default 3). */
    public enum Counted implements NumberedVariant {
        ONE, TWO;

        private static final VariantNumber TRAINS = new VariantNumber("trains", 1, 5, 3);

        @Override
        public VariantNumber number() {
            return this == TWO ? TRAINS : null;
        }
    }

    @GazePlayGame(id = "counted", category = GameCategory.ACTION_REACTION, variants = Counted.class)
    public static final class CountedGame implements Game<Counted> {
        @Override
        public void start(GameContext context, Counted variant) {
            STARTED_WITH.add(variant == Counted.TWO ? context.variantNumber() : -1);
        }
    }

    /** Two variants, no number. */
    public enum Plain { A, B }

    @GazePlayGame(id = "plain", category = GameCategory.ACTION_REACTION, variants = Plain.class)
    public static final class PlainGame implements Game<Plain> {
        @Override
        public void start(GameContext context, Plain variant) {
            // Nothing to do.
        }
    }

    @TempDir
    Path temp;

    private Stage stage;
    private StackPane root;
    private FxGazeService gaze;
    private StatsService statistics;
    private Navigator navigator;

    @BeforeEach
    void open() {
        STARTED_WITH.clear();
        statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        AppSettings settings = new AppSettings(Settings.defaults(), "mouse", "Q", temp.resolve("files"),
            AppSettings.GazeCursor.OFF, StatsPolicy.DEFAULT, HiddenGames.NONE);
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.ENGLISH,
            BundleTranslations.COMMON_BUNDLE);
        FxToolkit.run(() -> {
            root = new StackPane();
            stage = new Stage();
            stage.setScene(new Scene(root, 1280, 800));
            stage.show();
            gaze = new FxGazeService(Optional.empty());
            gaze.start();
            navigator = new Navigator(root, settings, texts, net.gazeplay.core.catalog.GameCatalog.discover(
                getClass().getClassLoader()), Optional.empty(), gaze, statistics);
        });
    }

    @AfterEach
    void close() {
        FxToolkit.run(() -> {
            navigator.leaveGame();
            navigator.close();
            gaze.close();
            stage.close();
        });
        statistics.close();
    }

    private void press(String styleClass) {
        FxToolkit.run(() -> {
            Node tile = root.lookup("." + styleClass);
            Event.fireEvent(tile, new MouseEvent(MouseEvent.MOUSE_PRESSED, 1, 1, 1, 1, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, true, null));
        });
    }

    private Node lookup(String styleClass) {
        return FxToolkit.call(() -> {
            root.applyCss();
            root.layout();
            return root.lookup("." + styleClass);
        });
    }

    @Test
    void tilesStepTheNumberWithinItsBoundsAndTheGameReceivesIt() throws InterruptedException {
        GameDescriptor game = GameDescriptor.of(CountedGame.class);
        FxToolkit.run(() -> navigator.chooseGame(game));
        assertThat(lookup("number-more")).isNotNull();
        assertThat(FxToolkit.call(() -> navigator.chosenNumber(game))).isEqualTo(3);
        // The tiles ignore a press right after the screen appeared (double press on the previous screen).
        TimeUnit.MILLISECONDS.sleep(450);

        press("number-more");
        assertThat(FxToolkit.call(() -> navigator.chosenNumber(game))).isEqualTo(4);
        assertThat(FxToolkit.call(() -> ((javafx.scene.control.Label) root.lookup(".variant-number")).getText()))
            .isEqualTo("4");
        for (int i = 0; i < 5; i++) {
            press("number-more");
        }
        assertThat(FxToolkit.call(() -> navigator.chosenNumber(game))).isEqualTo(5);
        for (int i = 0; i < 8; i++) {
            press("number-less");
        }
        assertThat(FxToolkit.call(() -> navigator.chosenNumber(game))).isEqualTo(1);
        press("number-more");

        FxToolkit.run(() -> navigator.startGame(game, Counted.TWO));
        assertThat(STARTED_WITH).containsExactly(2);
        // Kept for the next game and for the variant screen.
        FxToolkit.run(() -> navigator.startGame(game, Counted.ONE));
        FxToolkit.run(() -> navigator.startGame(game, Counted.TWO));
        assertThat(STARTED_WITH).containsExactly(2, -1, 2);
        FxToolkit.run(() -> navigator.chooseGame(game));
        assertThat(FxToolkit.call(() -> ((javafx.scene.control.Label) root.lookup(".variant-number")).getText()))
            .isEqualTo("2");
    }

    @Test
    void noNumberChooserForVariantsWithoutNumber() {
        FxToolkit.run(() -> navigator.chooseGame(GameDescriptor.of(PlainGame.class)));
        assertThat(lookup("tile")).isNotNull();
        assertThat(lookup("number-more")).isNull();
        assertThat(lookup("variant-number-row")).isNull();
    }
}
