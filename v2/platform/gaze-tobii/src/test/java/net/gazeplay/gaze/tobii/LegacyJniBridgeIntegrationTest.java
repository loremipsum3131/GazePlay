package net.gazeplay.gaze.tobii;

import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.gaze.ScreenGeometry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Runs the real legacy JNI library. Holds with or without a tracker connected: a valid position is
 * never delivered frozen for longer than the threshold. Without a tracker (CI), the source must end up
 * {@link GazeSourceStatus#UNAVAILABLE}. The natives are extracted into the test's own user.home.
 */
class LegacyJniBridgeIntegrationTest {

    @Test
    void realLibraryNeverDeliversAFrozenValidGaze() throws InterruptedException {
        assumeTrue(TobiiJniGazeSource.isSupported(System.getProperty("os.name"), System.getProperty("os.arch")),
            "Tobii natives exist for Windows and Linux x64 only");
        List<GazeSample> samples = new CopyOnWriteArrayList<>();
        GazeSourceStatus statusAfterWait;
        try (TobiiJniGazeSource source = new TobiiJniGazeSource(() -> new ScreenGeometry(0, 0, 1920, 1080))) {
            source.start(samples::add);
            TimeUnit.MILLISECONDS.sleep(TobiiJniGazeSource.FROZEN_THRESHOLD.plusMillis(1500).toMillis());
            statusAfterWait = source.status();
        }

        assertThat(samples).isNotEmpty();
        assertThat(longestFrozenValidRun(samples)).isLessThanOrEqualTo(
            TobiiJniGazeSource.FROZEN_THRESHOLD.plus(TobiiJniGazeSource.POLL_PERIOD.multipliedBy(5)));
        if (samples.stream().noneMatch(GazeSample::valid) || allValidAtSamePosition(samples)) {
            assertThat(statusAfterWait).isEqualTo(GazeSourceStatus.UNAVAILABLE);
        }
    }

    private static Duration longestFrozenValidRun(List<GazeSample> samples) {
        long longest = 0;
        GazeSample runStart = null;
        for (GazeSample sample : samples) {
            if (!sample.valid()) {
                runStart = null;
            } else if (runStart == null || runStart.screenX() != sample.screenX() || runStart.screenY() != sample.screenY()) {
                runStart = sample;
            } else {
                longest = Math.max(longest, sample.timestampNanos() - runStart.timestampNanos());
            }
        }
        return Duration.ofNanos(longest);
    }

    private static boolean allValidAtSamePosition(List<GazeSample> samples) {
        return samples.stream().filter(GazeSample::valid).map(s -> s.screenX() + ":" + s.screenY()).distinct().count() <= 1;
    }
}
