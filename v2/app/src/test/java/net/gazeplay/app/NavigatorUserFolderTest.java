package net.gazeplay.app;

import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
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
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.UserFolderVariant;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Variants chosen among the user's folders (v1 gazeplayEval: one variant per folder of {@code evals/}). */
@Tag("fx")
class NavigatorUserFolderTest {

    static final List<String> STARTED_WITH = new CopyOnWriteArrayList<>();

    /** The only variant: one of the folders of evals/. */
    public enum Evals implements UserFolderVariant {
        EVAL;

        @Override
        public String userFolder() {
            return "evals";
        }
    }

    @GazePlayGame(id = "evals", category = GameCategory.ACTION_REACTION, variants = Evals.class)
    public static final class EvalsGame implements Game<Evals> {
        @Override
        public void start(GameContext context, Evals variant) {
            STARTED_WITH.add(context.variantFolder().orElse("-"));
        }
    }

    /** As v1 WhereIsIt: the folders of whereisit/, and the one folder of the v1 setting WHERE_IS_IT_DIR. */
    public enum Custom implements UserFolderVariant {
        GRID;

        @Override
        public String userFolder() {
            return "whereisit";
        }

        @Override
        public String legacyFolderSetting() {
            return "WHERE_IS_IT_DIR";
        }
    }

    @GazePlayGame(id = "custom", category = GameCategory.SELECTION, variants = Custom.class)
    public static final class CustomGame implements Game<Custom> {
        @Override
        public void start(GameContext context, Custom variant) {
            STARTED_WITH.add(context.variantFolder().orElse("-"));
        }
    }

    @TempDir
    Path temp;

    private net.gazeplay.core.data.GameDataStore gameData;

    private Stage stage;
    private StackPane root;
    private FxGazeService gaze;
    private StatsService statistics;
    private Navigator navigator;

    private void open(Path files) {
        STARTED_WITH.clear();
        statistics = new StatsService(new StatsDirectory(temp.resolve("GazePlay/statistics")));
        AppSettings settings = new AppSettings(Settings.defaults(), "mouse", "Q", files,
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
                getClass().getClassLoader()), gaze, statistics);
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
        if (gameData != null) {
            gameData.close();
        }
    }

    /** A profile whose v1 settings name {@code folder} in {@code WHERE_IS_IT_DIR}, given to the navigator. */
    private void v1Profile(Path folder) throws java.io.IOException {
        Path profile = Files.createDirectories(temp.resolve("GazePlay"));
        java.util.Properties settings = new java.util.Properties();
        settings.setProperty("WHERE_IS_IT_DIR", folder.toAbsolutePath().toString());
        try (java.io.OutputStream out = Files.newOutputStream(profile.resolve("GazePlay.properties"))) {
            settings.store(out, null);
        }
        gameData = new net.gazeplay.core.data.GameDataStore(profile);
        FxToolkit.run(() -> navigator.storeGameDataIn(gameData));
    }

    private void press(int tile) {
        FxToolkit.run(() -> {
            Node node = root.lookupAll(".variant-folder").stream().toList().get(tile);
            Event.fireEvent(node, new MouseEvent(MouseEvent.MOUSE_PRESSED, 1, 1, 1, 1, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, true, null));
        });
    }

    @Test
    void theV1FolderOfTheProfileComesFirstAndIsKeptForPlayingAgain() throws Exception {
        Path files = temp.resolve("files");
        Files.createDirectories(files.resolve("whereisit/Animaux"));
        Path v1 = Files.createDirectories(temp.resolve("Où est-ce"));
        open(files);
        v1Profile(v1);
        GameDescriptor game = GameDescriptor.of(CustomGame.class);
        FxToolkit.run(() -> navigator.chooseGame(game));
        waitFor(() -> folderTiles().size() == 2);
        assertThat(folderTiles()).containsExactly("Où est-ce", "Animaux");
        assertThat(FxToolkit.call(() -> root.lookupAll(".variant-legacy-folder").size())).isEqualTo(1);
        TimeUnit.MILLISECONDS.sleep(450);
        press(0);
        assertThat(STARTED_WITH).containsExactly("Où est-ce");
        // Play again: the same folder.
        FxToolkit.run(() -> navigator.startGame(game, Custom.GRID));
        assertThat(STARTED_WITH).containsExactly("Où est-ce", "Où est-ce");
        // A folder of the files directory chosen next replaces it.
        FxToolkit.run(() -> navigator.chooseGame(game));
        waitFor(() -> folderTiles().size() == 2);
        TimeUnit.MILLISECONDS.sleep(450);
        press(1);
        assertThat(STARTED_WITH).containsExactly("Où est-ce", "Où est-ce", "Animaux");
    }

    @Test
    void theV1FolderAloneIsOfferedWithoutTheMessage() throws Exception {
        Path v1 = Files.createDirectories(temp.resolve("where-is-it"));
        open(temp.resolve("empty-files"));
        v1Profile(v1);
        FxToolkit.run(() -> navigator.chooseGame(GameDescriptor.of(CustomGame.class)));
        waitFor(() -> folderTiles().size() == 1);
        assertThat(folderTiles()).containsExactly("where-is-it");
        assertThat(FxToolkit.call(() -> root.lookup(".variant-no-folder"))).isNull();
    }

    private List<String> folderTiles() {
        return FxToolkit.call(() -> root.lookupAll(".variant-folder").stream()
            .map(tile -> ((Label) tile.lookup(".tile-label")).getText()).toList());
    }

    private void waitFor(java.util.function.BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 250 && !condition.getAsBoolean(); i++) {
            TimeUnit.MILLISECONDS.sleep(20);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    @Test
    void oneTilePerFolderAndTheGameReceivesTheChosenOne() throws Exception {
        Path files = temp.resolve("files");
        Files.createDirectories(files.resolve("evals/Lecture CP"));
        Files.createDirectories(files.resolve("evals/Animaux"));
        Files.createDirectories(files.resolve("evals/.cache"));
        Files.writeString(files.resolve("evals/readme.txt"), "not a folder");
        open(files);
        GameDescriptor game = GameDescriptor.of(EvalsGame.class);
        // A single variant, but a choice to make: the variant screen is shown.
        FxToolkit.run(() -> navigator.chooseGame(game));
        waitFor(() -> folderTiles().size() == 2);
        assertThat(folderTiles()).containsExactly("Animaux", "Lecture CP");
        // "Back" comes first: the folder tiles, added later, never move it under a still gaze.
        assertThat(FxToolkit.call(() -> {
            Node back = root.lookup(".variant-back");
            return back.getParent().getChildrenUnmodifiable().indexOf(back);
        })).isZero();
        // The tiles ignore a press right after the screen appeared (double press on the previous screen).
        TimeUnit.MILLISECONDS.sleep(450);
        FxToolkit.run(() -> {
            Node tile = root.lookupAll(".variant-folder").stream().toList().get(1);
            Event.fireEvent(tile, new MouseEvent(MouseEvent.MOUSE_PRESSED, 1, 1, 1, 1, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, true, null));
        });
        assertThat(STARTED_WITH).containsExactly("Lecture CP");
        assertThat(FxToolkit.call(() -> navigator.chosenFolder(game))).contains("Lecture CP");
        // Play again: the same folder.
        FxToolkit.run(() -> navigator.startGame(game, Evals.EVAL));
        assertThat(STARTED_WITH).containsExactly("Lecture CP", "Lecture CP");
    }

    @Test
    void sayWhereToPutTheFoldersWhenThereIsNone() throws Exception {
        Path files = temp.resolve("empty-files");
        open(files);
        FxToolkit.run(() -> navigator.chooseGame(GameDescriptor.of(EvalsGame.class)));
        waitFor(() -> FxToolkit.call(() -> root.lookup(".variant-no-folder")) != null);
        assertThat(FxToolkit.call(() -> ((Label) root.lookup(".variant-no-folder")).getText()))
            .contains(files.resolve("evals").toString());
        assertThat(folderTiles()).isEmpty();
        // Started otherwise (command line): no folder.
        FxToolkit.run(() -> navigator.startGame(GameDescriptor.of(EvalsGame.class), Evals.EVAL));
        assertThat(STARTED_WITH).containsExactly("-");
    }
}
