package net.gazeplay.app;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.GameCatalog;
import net.gazeplay.core.i18n.BundleTranslations;
import net.gazeplay.core.stats.GazeChannel;
import net.gazeplay.core.stats.GazeTrace;
import net.gazeplay.core.stats.SessionRecord;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** The statistics screen on a real stage, over a temporary statistics directory. */
@Tag("fx")
class StatisticsScreenTest {

    @TempDir
    Path temp;

    private Stage stage;
    private StatisticsScreen screen;
    private StatsService statistics;

    @AfterEach
    void close() {
        FxToolkit.run(() -> {
            if (screen != null) {
                screen.close();
            }
            if (stage != null) {
                stage.close();
            }
        });
        if (statistics != null) {
            statistics.close();
        }
    }

    private static SessionRecord game(int minute, int goals) {
        OffsetDateTime start = OffsetDateTime.of(2026, 12, 11, 10, minute, 0, 0, ZoneOffset.UTC);
        GazeTrace trace = new GazeTrace();
        for (int i = 0; i < 60; i++) {
            trace.add(i * 33L, 0.3 + i / 300.0, 0.6, i % 2 == 0 ? GazeChannel.GAZE : GazeChannel.MOUSE);
        }
        return new SessionRecord(2, "bubbles", "ColoredBubbles", "COLOR", 1, start, start.plusSeconds(90),
            1280, 800, goals, 10, 2, List.of(1000L, 2000L), trace);
    }

    private void open(Path statisticsDirectory, Path exportTo) throws Exception {
        open(statisticsDirectory, exportTo, false);
    }

    private void open(Path statisticsDirectory, Path exportTo, boolean gazeDrivenCursor) throws Exception {
        StatsDirectory directory = new StatsDirectory(statisticsDirectory);
        directory.save(game(0, 3));
        directory.save(game(5, 7));
        statistics = new StatsService(directory);
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.ENGLISH,
            BundleTranslations.COMMON_BUNDLE);
        GameCatalog catalog = GameCatalog.discover(getClass().getClassLoader());
        FxToolkit.run(() -> {
            screen = new StatisticsScreen(statistics, texts, catalog, Locale.ENGLISH, () -> { },
                owner -> Optional.of(exportTo), gazeDrivenCursor);
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(screen.view()), 1400, 900));
            stage.show();
        });
    }

    private <T extends Node> T lookup(String id, Class<T> type) {
        return FxToolkit.call(() -> type.cast(stage.getScene().lookup("#" + id)));
    }

    private static void waitFor(String what, BooleanSupplier condition) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!FxToolkit.call(condition::getAsBoolean)) {
            if (System.nanoTime() > end) {
                throw new AssertionError("Timed out waiting for " + what);
            }
            TimeUnit.MILLISECONDS.sleep(20);
        }
    }

    @Test
    void showsTheGamesTheirResultsAndHeatMap() throws Exception {
        open(temp.resolve("statistics"), temp.resolve("export.zip"));
        @SuppressWarnings("unchecked")
        ListView<StatsDirectory.StoredSession> list = lookup("stats-sessions", ListView.class);
        waitFor("the list", () -> list.getItems().size() == 2);
        // Most recent first, selected.
        assertThat(FxToolkit.call(() -> list.getSelectionModel().getSelectedItem().summary().goalsReached())).isEqualTo(7);
        ImageView heat = lookup("stats-heatmap", ImageView.class);
        waitFor("the heat map", () -> heat.getImage() != null);
        Label results = lookup("stats-results", Label.class);
        assertThat(FxToolkit.call(results::getText)).contains("Goals: 7 / 10", "Mistakes: 2", "1 min 30 s");

        FxToolkit.run(() -> list.getSelectionModel().select(1));
        waitFor("the other game", () -> results.getText().contains("Goals: 3 / 10") && heat.getImage() != null);

        Button replay = lookup("stats-replay", Button.class);
        FxToolkit.run(replay::fire);
        assertThat(FxToolkit.call(heat::isVisible)).as("the replay hides the heat map").isFalse();
        // The trace lasts 2 s: the replay ends by itself.
        waitFor("the end of the replay", heat::isVisible);
    }

    @Test
    void exportsAndDeletesAfterConfirmation() throws Exception {
        Path directory = temp.resolve("statistics");
        Path zip = temp.resolve("export.zip");
        open(directory, zip);
        @SuppressWarnings("unchecked")
        ListView<StatsDirectory.StoredSession> list = lookup("stats-sessions", ListView.class);
        waitFor("the list", () -> list.getItems().size() == 2);
        Label status = lookup("stats-status", Label.class);

        FxToolkit.run(lookup("stats-export", Button.class)::fire);
        waitFor("the export", () -> status.getText().startsWith("2 files exported"));
        assertThat(zip).isRegularFile();

        // Asking is not deleting: cancel keeps everything.
        FxToolkit.run(lookup("stats-delete", Button.class)::fire);
        Button confirm = lookup("stats-delete-confirm", Button.class);
        assertThat(FxToolkit.call(() -> confirm.getParent().isVisible())).isTrue();
        FxToolkit.run(lookup("stats-delete-cancel", Button.class)::fire);
        assertThat(FxToolkit.call(() -> confirm.getParent().isVisible())).isFalse();
        assertThat(FxToolkit.call(() -> list.getItems().size())).isEqualTo(2);

        FxToolkit.run(lookup("stats-delete", Button.class)::fire);
        FxToolkit.run(confirm::fire);
        waitFor("the deletion", () -> status.getText().equals("2 files deleted."));
        assertThat(FxToolkit.call(() -> list.getItems().size())).isZero();
        try (Stream<Path> files = Files.list(directory)) {
            assertThat(files).isEmpty();
        }
    }

    /**
     * Gaze-driven cursor: the program that moves the pointer clicks wherever the user looks. "Yes" is enabled
     * only after a delay, and pressed only by a pointer that came onto it once enabled.
     */
    @Test
    void withAGazeDrivenCursorTheDeletionNeedsADelayAndAPointerThatComesOntoYes() throws Exception {
        Path directory = temp.resolve("statistics");
        open(directory, temp.resolve("export.zip"), true);
        @SuppressWarnings("unchecked")
        ListView<StatsDirectory.StoredSession> list = lookup("stats-sessions", ListView.class);
        waitFor("the list", () -> list.getItems().size() == 2);
        Button confirm = lookup("stats-delete-confirm", Button.class);

        FxToolkit.run(lookup("stats-delete", Button.class)::fire);
        assertThat(FxToolkit.call(confirm::isDisabled)).as("not at once").isTrue();
        FxToolkit.run(confirm::fire);
        enter(confirm);
        FxToolkit.run(confirm::fire);

        waitFor("the delay", () -> !confirm.isDisabled());
        FxToolkit.run(confirm::fire);
        assertThat(FxToolkit.call(() -> list.getItems().size())).as("a pointer already resting there").isEqualTo(2);

        enter(confirm);
        FxToolkit.run(confirm::fire);
        waitFor("the deletion", () -> list.getItems().isEmpty());
        try (Stream<Path> files = Files.list(directory)) {
            assertThat(files).isEmpty();
        }
    }

    private static void enter(Node node) {
        FxToolkit.run(() -> javafx.event.Event.fireEvent(node, new javafx.scene.input.MouseEvent(
            javafx.scene.input.MouseEvent.MOUSE_ENTERED, 1, 1, 1, 1, javafx.scene.input.MouseButton.NONE, 0,
            false, false, false, false, false, false, false, false, false, false, null)));
    }
}
