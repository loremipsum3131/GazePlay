package net.gazeplay.gaze;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GAZE-COMPAT invariant 3: the action fires after FIXATION_LENGTH of continuous gaze. */
class DwellDetectorTest {

    private static final long MS = 1_000_000;
    private final AtomicInteger fired = new AtomicInteger();

    private static GazeSample at(long ms) {
        return GazeSample.at(0, 0, ms * MS, "test");
    }

    @Test
    void firesOnceAfterTheFixationLengthEvenWithoutNewSamples() {
        DwellDetector dwell = new DwellDetector(Duration.ofMillis(500), false, fired::incrementAndGet);

        dwell.onGaze(GazeEventType.ENTERED, at(1000));
        dwell.tick(1499 * MS);
        assertThat(fired).hasValue(0);
        assertThat(dwell.progress(1250 * MS)).isEqualTo(0.5);

        dwell.tick(1500 * MS);
        dwell.tick(3000 * MS);
        assertThat(fired).hasValue(1);
        assertThat(dwell.progress(3000 * MS)).isEqualTo(1.0);
    }

    @Test
    void leavingTheTargetResetsTheFixation() {
        DwellDetector dwell = new DwellDetector(Duration.ofMillis(500), false, fired::incrementAndGet);

        dwell.onGaze(GazeEventType.ENTERED, at(0));
        dwell.onGaze(GazeEventType.MOVED, at(400));
        dwell.onGaze(GazeEventType.EXITED, at(450));
        dwell.tick(1000 * MS);
        assertThat(fired).hasValue(0);
        assertThat(dwell.progress(1000 * MS)).isZero();

        dwell.onGaze(GazeEventType.ENTERED, at(1000));
        dwell.onGaze(GazeEventType.MOVED, at(1500));
        assertThat(fired).hasValue(1);
    }

    @Test
    void canFireAgainAfterLeavingAndComingBack() {
        DwellDetector dwell = new DwellDetector(Duration.ofMillis(100), false, fired::incrementAndGet);

        dwell.onGaze(GazeEventType.ENTERED, at(0));
        dwell.tick(100 * MS);
        dwell.onGaze(GazeEventType.EXITED, at(150));
        dwell.onGaze(GazeEventType.ENTERED, at(200));
        dwell.tick(300 * MS);

        assertThat(fired).hasValue(2);
    }

    @Test
    void repeatingDwellFiresEveryFixationLength() {
        DwellDetector dwell = new DwellDetector(Duration.ofMillis(100), true, fired::incrementAndGet);

        dwell.onGaze(GazeEventType.ENTERED, at(0));
        for (long ms = 0; ms <= 350; ms += 10) {
            dwell.tick(ms * MS);
        }

        assertThat(fired).hasValue(3);
    }

    @Test
    void worksWithTheDispatcher() {
        GazeDispatcher dispatcher = new GazeDispatcher();
        DwellDetector dwell = new DwellDetector(Duration.ofMillis(500), false, fired::incrementAndGet);
        GazeTarget everywhere = new GazeTarget() {
            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public boolean contains(double x, double y) {
                return true;
            }
        };
        dispatcher.register(everywhere, dwell);

        for (long ms = 0; ms <= 600; ms += 16) {
            dispatcher.dispatch(at(ms));
            dwell.tick(ms * MS);
        }

        assertThat(fired).hasValue(1);
    }

    /** v1 ProgressButton: 300 ms start delay, then FIXATION_LENGTH. */
    @Test
    void startDelayPostponesTheFixationAndItsProgress() {
        DwellDetector dwell = new DwellDetector(DwellDetector.V1_BUTTON_START_DELAY, Duration.ofMillis(500), false,
            fired::incrementAndGet);

        dwell.onGaze(GazeEventType.ENTERED, at(0));
        assertThat(dwell.progress(300 * MS)).isZero();
        assertThat(dwell.progress(550 * MS)).isEqualTo(0.5);
        dwell.tick(799 * MS);
        assertThat(fired).hasValue(0);
        dwell.tick(800 * MS);
        assertThat(fired).hasValue(1);
    }

    @Test
    void startDelayAppliesOnlyToTheFirstFixationOfARepeatingDwell() {
        DwellDetector dwell = new DwellDetector(Duration.ofMillis(300), Duration.ofMillis(100), true,
            fired::incrementAndGet);

        dwell.onGaze(GazeEventType.ENTERED, at(0));
        for (long ms = 0; ms <= 600; ms += 10) {
            dwell.tick(ms * MS);
        }

        assertThat(fired).hasValue(3); // 400, 500, 600 ms
    }

    @Test
    void rejectsNonPositiveFixation() {
        assertThatThrownBy(() -> new DwellDetector(Duration.ZERO, false, () -> { }))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
