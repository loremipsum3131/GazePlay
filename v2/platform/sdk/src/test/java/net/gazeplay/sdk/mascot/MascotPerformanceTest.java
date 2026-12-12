package net.gazeplay.sdk.mascot;

import javafx.animation.AnimationTimer;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rendering cost of 1, 5 and 20 animated mascots (breathing, hops and waves in turn, pupils following a moving
 * point, blinks), and 20 with the halo: frames per second and frame intervals measured by the JavaFX pulse for 3 s.
 * Written to {@code build/reports/mascot-performance.txt}. On a virtual display with software rendering (CI, Xephyr)
 * the figures are an order of magnitude only: real figures come from the target hardware (Studio counter).
 */
@Tag("fx")
class MascotPerformanceTest {

    private static final long MEASURE_NANOS = 3_000_000_000L;
    private static final long WARM_UP_NANOS = 700_000_000L;
    private static final List<MascotPreset> PRESETS = List.of(MascotPreset.values());
    private static final List<Emotion> EMOTIONS = List.of(Emotion.values());

    record Measure(String label, int mascots, double fps, double meanMillis, double p95Millis, double maxMillis) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%-22s %3d mascots: %5.1f frames/s, frame %5.1f ms (p95 %5.1f, max %5.1f)",
                label, mascots, fps, meanMillis, p95Millis, maxMillis);
        }
    }

    @Test
    void measuresOneFiveAndTwentyAnimatedMascots() throws Exception {
        List<Measure> measures = new ArrayList<>();
        measures.add(measure("animated", 1, false));
        measures.add(measure("animated", 5, false));
        measures.add(measure("animated", 20, false));
        measures.add(measure("animated + halo", 20, true));
        StringBuilder report = new StringBuilder("BlooBloop rendering (JavaFX pulse, prism.order=")
            .append(System.getProperty("prism.order", "default")).append(", ")
            .append(System.getProperty("os.name")).append(", ").append(Runtime.getRuntime().availableProcessors())
            .append(" CPUs; order of magnitude only on a virtual display)\n");
        measures.forEach(measure -> report.append(measure).append('\n'));
        Path out = Path.of("build", "reports", "mascot-performance.txt");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report);
        for (Measure measure : measures) {
            // Sanity only: the figures themselves are recorded, not judged here.
            assertThat(measure.fps()).as(measure.toString()).isGreaterThan(2);
        }
    }

    private Measure measure(String label, int count, boolean halo) throws InterruptedException {
        List<Long> intervals = new ArrayList<>();
        long[] start = {0};
        long[] last = {0};
        Stage[] stage = new Stage[1];
        List<MascotView> mascots = new ArrayList<>();
        AnimationTimer[] timer = new AnimationTimer[1];
        Fx.run(() -> {
            Pane root = new Pane();
            stage[0] = new Stage();
            stage[0].setScene(new Scene(root, 1280, 800));
            stage[0].show();
            int columns = count == 1 ? 1 : 5;
            double size = count == 1 ? 400 : 200;
            for (int i = 0; i < count; i++) {
                MascotView mascot = new MascotView();
                mascot.setSize(size);
                mascot.setHalo(halo);
                mascot.setPalette(PRESETS.get(i % PRESETS.size()).palette());
                mascot.setEmotion(EMOTIONS.get(i % EMOTIONS.size()));
                mascot.relocate(40 + (i % columns) * 240, 20 + (i / columns) * 190);
                mascot.setAutoBlink(true);
                mascot.play(MascotAnimation.IDLE);
                mascots.add(mascot);
                root.getChildren().add(mascot);
            }
            timer[0] = new AnimationTimer() {
                private long frame;

                @Override
                public void handle(long now) {
                    frame++;
                    if (start[0] == 0) {
                        start[0] = now;
                    }
                    // A moving point for the eyes, and a hop or a wave every 20 frames, in turn.
                    double angle = frame / 30.0;
                    Point2D point = new Point2D(128 + 300 * Math.cos(angle), 128 + 300 * Math.sin(angle));
                    for (int i = 0; i < mascots.size(); i++) {
                        MascotView mascot = mascots.get(i);
                        mascot.lookAtLocal(point);
                        if ((frame + i) % 20 == 0) {
                            mascot.play(i % 2 == 0 ? MascotAnimation.CELEBRATE : MascotAnimation.WAVE);
                        }
                    }
                    if (now - start[0] >= WARM_UP_NANOS && last[0] != 0) {
                        intervals.add(now - last[0]);
                    }
                    last[0] = now;
                }
            };
            timer[0].start();
        });
        Thread.sleep((WARM_UP_NANOS + MEASURE_NANOS) / 1_000_000L);
        List<Long> measured = Fx.call(() -> {
            timer[0].stop();
            mascots.forEach(MascotView::dispose);
            stage[0].close();
            return List.copyOf(intervals);
        });
        long[] values = measured.stream().mapToLong(Long::longValue).sorted().toArray();
        double total = Arrays.stream(values).sum() / 1e6;
        double mean = values.length == 0 ? Double.NaN : total / values.length;
        double p95 = values.length == 0 ? Double.NaN : values[(int) Math.min(values.length - 1,
            Math.round(values.length * 0.95))] / 1e6;
        double max = values.length == 0 ? Double.NaN : values[values.length - 1] / 1e6;
        return new Measure(label, count, values.length == 0 ? 0 : 1000 / mean, mean, p95, max);
    }
}
