package net.gazeplay.core.session;

import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.TestGame;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsPolicy;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.Report;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** {@link Report} of a session (ADR-0015): written next to the statistics, or not at all with {@code none}. */
@Tag("fx")
class GameSessionReportTest {

    @TempDir
    Path temp;

    private Pane area;
    private Stage stage;
    private FxGazeService gaze;

    @BeforeEach
    void show() {
        gaze = FxToolkit.call(() -> {
            area = new Pane();
            stage = new Stage();
            stage.setScene(new Scene(area, 600, 400));
            stage.show();
            FxGazeService service = new FxGazeService(Optional.empty());
            service.start();
            return service;
        });
    }

    @AfterEach
    void close() {
        FxToolkit.run(() -> {
            gaze.close();
            stage.close();
        });
    }

    private Report.Outcome report(StatsService service, StatsPolicy.Recording recording) throws Exception {
        CompletableFuture<Report.Outcome> outcome = new CompletableFuture<>();
        GameSession session = FxToolkit.call(() -> {
            GameSession created = new GameSession(GameDescriptor.of(TestGame.class), TestGame.Level.HARD,
                Settings.defaults(), gaze, area, () -> { }, 7);
            created.recordStatistics(service, recording);
            created.start();
            assertThatThrownBy(() -> created.report().save(List.of(), outcome::complete))
                .isInstanceOf(IllegalArgumentException.class);
            created.report().save(List.of(List.of("Item", "Result"), List.of("1", "Correct")), outcome::complete);
            return created;
        });
        Report.Outcome result = outcome.get(10, TimeUnit.SECONDS);
        FxToolkit.run(session::close);
        return result;
    }

    private static List<Path> reports(Path statistics) throws Exception {
        if (!Files.exists(statistics)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(statistics)) {
            return files.filter(file -> file.getFileName().toString().endsWith("-report.csv")).toList();
        }
    }

    @Test
    void aReportIsWrittenNextToTheStatisticsOfTheGame() throws Exception {
        Path statistics = temp.resolve("GazePlay/statistics");
        try (StatsService service = new StatsService(new StatsDirectory(statistics))) {
            assertThat(report(service, StatsPolicy.Recording.SUMMARY)).isEqualTo(Report.Outcome.SAVED);
        }
        List<Path> written = reports(statistics);
        assertThat(written).hasSize(1);
        // No v1 name: the folder of its v2 identifier.
        assertThat(written.get(0).getParent().getParent().getFileName().toString()).isEqualTo("test-game");
        assertThat(Files.readString(written.get(0), StandardCharsets.UTF_8))
            .isEqualTo("\uFEFFItem;Result\r\n1;Correct\r\n");
    }

    @Test
    void noReportWhenTheProfileRecordsNoStatistics() throws Exception {
        Path statistics = temp.resolve("GazePlay/statistics");
        try (StatsService service = new StatsService(new StatsDirectory(statistics))) {
            assertThat(report(service, StatsPolicy.Recording.NONE)).isEqualTo(Report.Outcome.NOT_RECORDED);
        }
        assertThat(reports(statistics)).isEmpty();
    }
}
