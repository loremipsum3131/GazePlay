package net.gazeplay.core.session;

import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.TestGame;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.stats.SessionRecord;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsPolicy;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.ScriptedGazeSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** {@code STATS_RECORDING} (ADR-0012): what a session records and writes in each mode. */
@Tag("fx")
class GameSessionRecordingModesTest {

    @TempDir
    Path temp;

    private final ScriptedGazeSource tracker = new ScriptedGazeSource();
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
            FxGazeService service = new FxGazeService(Optional.of(tracker));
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

    /** Plays a game in {@code recording} mode; returns the gaze registrations made by the session at start. */
    private int play(StatsService service, StatsPolicy.Recording recording) throws Exception {
        int before = FxToolkit.call(gaze::registeredCount);
        GameSession session = FxToolkit.call(() -> {
            GameSession created = new GameSession(GameDescriptor.of(TestGame.class), TestGame.Level.HARD,
                Settings.defaults(), gaze, area, () -> { }, 7);
            if (recording != null) {
                created.recordStatistics(service, recording);
            }
            created.start();
            return created;
        });
        int registered = FxToolkit.call(gaze::registeredCount) - before;
        double[] point = FxToolkit.call(() -> {
            var screen = area.localToScreen(500, 300);
            return new double[] {screen.getX(), screen.getY()};
        });
        for (int i = 0; i < 40; i++) {
            tracker.lookAt(point[0], point[1]);
            TimeUnit.MILLISECONDS.sleep(10);
        }
        TimeUnit.MILLISECONDS.sleep(100);
        FxToolkit.run(session::close);
        FxToolkit.run(session::close);
        assertThat(FxToolkit.call(gaze::registeredCount)).isEqualTo(before);
        return registered;
    }

    /** The sessions saved, once the save (on the writing thread) is done. */
    private static List<StatsDirectory.StoredSession> saved(StatsService service) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        List<StatsDirectory.StoredSession> saved = service.list().get(10, TimeUnit.SECONDS);
        while (saved.isEmpty() && System.nanoTime() < end) {
            TimeUnit.MILLISECONDS.sleep(20);
            saved = service.list().get(10, TimeUnit.SECONDS);
        }
        return saved;
    }

    @Test
    void eachModeRecordsWhatItSays() throws Exception {
        int withoutStatistics = play(null, null);

        Path fullDirectory = temp.resolve("full").resolve("statistics");
        try (StatsService service = new StatsService(new StatsDirectory(fullDirectory))) {
            assertThat(play(service, StatsPolicy.Recording.FULL)).as("one recording of the positions")
                .isEqualTo(withoutStatistics + 1);
            List<StatsDirectory.StoredSession> saved = saved(service);
            assertThat(saved).hasSize(1);
            SessionRecord record = service.load(saved.get(0).file()).get(10, TimeUnit.SECONDS);
            assertThat(record.trace().recorded()).isTrue();
            assertThat(record.trace().size()).isPositive();
        }

        Path summaryDirectory = temp.resolve("summary").resolve("statistics");
        try (StatsService service = new StatsService(new StatsDirectory(summaryDirectory))) {
            assertThat(play(service, StatsPolicy.Recording.SUMMARY)).as("no position asked for: no cost")
                .isEqualTo(withoutStatistics);
            List<StatsDirectory.StoredSession> saved = saved(service);
            TimeUnit.MILLISECONDS.sleep(200);
            assertThat(service.list().get(10, TimeUnit.SECONDS)).as("saved once, closed twice").hasSize(1);
            assertThat(Files.readString(saved.get(0).file())).doesNotContain("points");
            SessionRecord record = service.load(saved.get(0).file()).get(10, TimeUnit.SECONDS);
            assertThat(record.trace().recorded()).isFalse();
            assertThat(record.gameId()).isEqualTo("test-game");
            assertThat(record.goalsToReach()).isEqualTo(1);
        }

        Path noneDirectory = temp.resolve("none").resolve("statistics");
        try (StatsService service = new StatsService(new StatsDirectory(noneDirectory))) {
            assertThat(play(service, StatsPolicy.Recording.NONE)).isEqualTo(withoutStatistics);
        }
        // Closed: every write asked for is done.
        assertThat(noneDirectory).as("no file, no folder").doesNotExist();
    }
}
