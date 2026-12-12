package net.gazeplay.core.session;

import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import net.gazeplay.core.catalog.TestGame;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.stats.GazeChannel;
import net.gazeplay.core.stats.SessionRecord;
import net.gazeplay.core.stats.StatsDirectory;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.ScriptedGazeSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** A real session records the tracker's samples and saves them when closed. */
@Tag("fx")
class GameSessionStatisticsTest {

    @TempDir
    Path statistics;

    @Test
    void aClosedSessionSavesItsGameAndGaze() throws Exception {
        ScriptedGazeSource tracker = new ScriptedGazeSource();
        Pane[] area = new Pane[1];
        Stage[] stage = new Stage[1];
        FxGazeService gaze = FxToolkit.call(() -> {
            area[0] = new Pane();
            stage[0] = new Stage();
            stage[0].setScene(new Scene(area[0], 600, 400));
            stage[0].show();
            FxGazeService service = new FxGazeService(Optional.of(tracker));
            service.start();
            return service;
        });
        try (StatsService service = new StatsService(new StatsDirectory(statistics))) {
            GameSession session = FxToolkit.call(() -> {
                GameSession created = new GameSession(GameDescriptor.of(TestGame.class), TestGame.Level.HARD,
                    Settings.defaults(), gaze, area[0], () -> { }, 7);
                created.recordStatistics(service);
                created.start();
                return created;
            });
            // Away from the game's target: the game must not end by itself.
            double[] point = FxToolkit.call(() -> {
                var screen = area[0].localToScreen(500, 300);
                return new double[] {screen.getX(), screen.getY()};
            });
            long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500);
            while (System.nanoTime() < end) {
                tracker.lookAt(point[0], point[1]);
                TimeUnit.MILLISECONDS.sleep(5);
            }
            TimeUnit.MILLISECONDS.sleep(100);
            FxToolkit.run(session::close);
            assertThat(FxToolkit.call(gaze::registeredCount)).isZero();

            // Saved on the writing thread, listed on the reading thread: wait for the save.
            List<StatsDirectory.StoredSession> saved = service.list().get(10, TimeUnit.SECONDS);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (saved.isEmpty() && System.nanoTime() < deadline) {
                TimeUnit.MILLISECONDS.sleep(20);
                saved = service.list().get(10, TimeUnit.SECONDS);
            }
            assertThat(saved).hasSize(1);
            assertThat(saved.get(0).file().getParent().getParent().getFileName()).hasToString("test-game");
            SessionRecord record = service.load(saved.get(0).file()).get(10, TimeUnit.SECONDS);
            assertThat(record.gameId()).isEqualTo("test-game");
            assertThat(record.variant()).isEqualTo("HARD");
            assertThat(record.seed()).isEqualTo(7);
            assertThat(record.goalsToReach()).isEqualTo(1);
            assertThat(record.areaWidth()).isEqualTo(600);
            // 30 Hz at most over about 0.6 s.
            assertThat(record.trace().size()).isBetween(5, 20);
            assertThat(record.trace().channel(0)).isEqualTo(GazeChannel.GAZE);
            assertThat(record.trace().x(0)).isCloseTo(500.0 / 600, org.assertj.core.data.Offset.offset(0.01));
        } finally {
            FxToolkit.run(() -> {
                gaze.close();
                stage[0].close();
            });
        }
    }
}
