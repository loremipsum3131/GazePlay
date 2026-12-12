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
import net.gazeplay.core.stats.StatsPolicy;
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
        open(statisticsDirectory, owner -> Optional.of(exportTo), gazeDrivenCursor, StatsPolicy.DEFAULT,
            List.of(game(0, 3), game(5, 7)));
    }

    private void open(Path statisticsDirectory, StatisticsScreen.ExportTarget exportTarget, boolean gazeDrivenCursor,
                      StatsPolicy policy, List<SessionRecord> games) throws Exception {
        StatsDirectory directory = new StatsDirectory(statisticsDirectory);
        for (SessionRecord game : games) {
            directory.save(game);
        }
        statistics = new StatsService(directory);
        BundleTranslations texts = BundleTranslations.load(getClass().getClassLoader(), Locale.ENGLISH,
            BundleTranslations.COMMON_BUNDLE);
        GameCatalog catalog = GameCatalog.discover(getClass().getClassLoader());
        FxToolkit.run(() -> {
            screen = new StatisticsScreen(statistics, texts, catalog, Locale.ENGLISH, () -> { },
                exportTarget, gazeDrivenCursor, policy);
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
        FxToolkit.run(lookup("stats-export-confirm", Button.class)::fire);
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

    /** ADR-0012: the zip holds sensitive data, unencrypted; the user is told before choosing the file. */
    @Test
    void theExportWarnsBeforeTheFileIsChosen() throws Exception {
        Path zip = temp.resolve("export.zip");
        java.util.concurrent.atomic.AtomicInteger asked = new java.util.concurrent.atomic.AtomicInteger();
        open(temp.resolve("statistics"), owner -> {
            asked.incrementAndGet();
            return Optional.of(zip);
        }, false, StatsPolicy.DEFAULT, List.of(game(0, 3)));
        @SuppressWarnings("unchecked")
        ListView<StatsDirectory.StoredSession> list = lookup("stats-sessions", ListView.class);
        waitFor("the list", () -> list.getItems().size() == 1);
        Node warning = lookup("stats-export-warning", Node.class);
        assertThat(FxToolkit.call(warning::isVisible)).isFalse();

        FxToolkit.run(lookup("stats-export", Button.class)::fire);
        assertThat(FxToolkit.call(warning::isVisible)).isTrue();
        assertThat(FxToolkit.call(lookup("stats-export-warning-text", Label.class)::getText))
            .contains("sensitive", "not encrypted");
        assertThat(asked).as("no file chosen before the warning is accepted").hasValue(0);

        FxToolkit.run(lookup("stats-export-cancel", Button.class)::fire);
        assertThat(FxToolkit.call(warning::isVisible)).isFalse();
        assertThat(asked).hasValue(0);
        assertThat(zip).doesNotExist();

        // Asking to delete hides the export warning, and the reverse.
        FxToolkit.run(lookup("stats-export", Button.class)::fire);
        FxToolkit.run(lookup("stats-delete", Button.class)::fire);
        assertThat(FxToolkit.call(warning::isVisible)).isFalse();
        FxToolkit.run(lookup("stats-export", Button.class)::fire);
        Button deleteConfirm = lookup("stats-delete-confirm", Button.class);
        assertThat(FxToolkit.call(() -> deleteConfirm.getParent().isVisible())).isFalse();

        FxToolkit.run(lookup("stats-export-confirm", Button.class)::fire);
        Label status = lookup("stats-status", Label.class);
        waitFor("the export", () -> status.getText().startsWith("1 files exported"));
        assertThat(asked).hasValue(1);
        assertThat(FxToolkit.call(warning::isVisible)).isFalse();
    }

    /** ADR-0012: the screen says what is recorded and kept, and a summary-only game has no trace to show. */
    @Test
    void saysWhatIsRecordedAndShowsAGameWithoutTrace() throws Exception {
        SessionRecord full = game(0, 3);
        SessionRecord summary = new SessionRecord(2, "bubbles", "ColoredBubbles", "COLOR", 1,
            full.start().plusMinutes(5), full.start().plusMinutes(6), 1280, 800, 4, 10, 0, List.of(1000L),
            GazeTrace.notRecorded());
        open(temp.resolve("statistics"), owner -> Optional.empty(), false,
            new StatsPolicy(StatsPolicy.Recording.SUMMARY, 90), List.of(full, summary));
        assertThat(FxToolkit.call(lookup("stats-privacy", Label.class)::getText))
            .contains("Summary only", "90 days", "stay on this computer");
        @SuppressWarnings("unchecked")
        ListView<StatsDirectory.StoredSession> list = lookup("stats-sessions", ListView.class);
        waitFor("the list", () -> list.getItems().size() == 2);
        Label results = lookup("stats-results", Label.class);
        // The summary-only game is the most recent, selected first.
        waitFor("the game without trace", () -> results.getText().contains("No gaze trace recorded"));
        assertThat(FxToolkit.call(results::getText)).contains("Goals: 4 / 10");
        assertThat(FxToolkit.call(lookup("stats-replay", Button.class)::isDisabled)).isTrue();

        FxToolkit.run(() -> list.getSelectionModel().select(1));
        waitFor("the full game", () -> results.getText().contains("Goals: 3 / 10"));
        assertThat(FxToolkit.call(results::getText)).doesNotContain("No gaze trace recorded");
    }

    private static void enter(Node node) {
        FxToolkit.run(() -> javafx.event.Event.fireEvent(node, new javafx.scene.input.MouseEvent(
            javafx.scene.input.MouseEvent.MOUSE_ENTERED, 1, 1, 1, 1, javafx.scene.input.MouseButton.NONE, 0,
            false, false, false, false, false, false, false, false, false, false, null)));
    }
}
