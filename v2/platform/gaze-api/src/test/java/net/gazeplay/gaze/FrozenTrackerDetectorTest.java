package net.gazeplay.gaze;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** GAZE-COMPAT invariant 6: a constant position (legacy Tobii error = screen centre) is reported. */
class FrozenTrackerDetectorTest {

    private static final long MS = 1_000_000;
    private final FrozenTrackerDetector detector = new FrozenTrackerDetector(Duration.ofSeconds(2));

    @Test
    void constantPositionForLongerThanTheThresholdIsFrozen() {
        for (long t = 0; t < 1990; t += 10) {
            assertThat(detector.update(GazeSample.at(960, 540, t * MS, "tobii"))).isFalse();
        }
        assertThat(detector.update(GazeSample.at(960, 540, 2000 * MS, "tobii"))).isTrue();
        assertThat(detector.isFrozen()).isTrue();
    }

    @Test
    void anyMovementResetsTheDetection() {
        detector.update(GazeSample.at(960, 540, 0, "tobii"));
        detector.update(GazeSample.at(960, 540, 1500 * MS, "tobii"));
        detector.update(GazeSample.at(961, 540, 1600 * MS, "tobii"));

        assertThat(detector.update(GazeSample.at(961, 540, 3000 * MS, "tobii"))).isFalse();
        assertThat(detector.update(GazeSample.at(961, 540, 3600 * MS, "tobii"))).isTrue();
    }

    @Test
    void invalidSamplesAreNotAFrozenTracker() {
        detector.update(GazeSample.at(960, 540, 0, "tobii"));
        detector.update(GazeSample.invalid(1000 * MS, "tobii"));

        assertThat(detector.update(GazeSample.at(960, 540, 2500 * MS, "tobii"))).isFalse();
    }
}
