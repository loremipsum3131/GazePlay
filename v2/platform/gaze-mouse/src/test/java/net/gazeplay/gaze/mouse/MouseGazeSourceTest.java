package net.gazeplay.gaze.mouse;

import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceContract;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MouseGazeSourceTest {

    @Nested
    class Contract extends GazeSourceContract {
        private double x;

        @Override
        protected GazeSource createSource() {
            return new MouseGazeSource();
        }

        @Override
        protected void produceInput(GazeSource source) {
            x += 1;
            ((MouseGazeSource) source).pointerMoved(x, 10);
        }
    }

    @Test
    void forwardsPointerPositionsAsValidSamples() {
        List<GazeSample> samples = new ArrayList<>();
        MouseGazeSource source = new MouseGazeSource(() -> 42);
        source.start(samples::add);

        source.pointerMoved(1920.5, -30);

        assertThat(samples).singleElement().satisfies(sample -> {
            assertThat(sample.valid()).isTrue();
            assertThat(sample.screenX()).isEqualTo(1920.5);
            assertThat(sample.screenY()).isEqualTo(-30);
            assertThat(sample.timestampNanos()).isEqualTo(42);
            assertThat(sample.sourceId()).isEqualTo("mouse_control");
        });
    }

    @Test
    void neverEmitsInvalidSamplesAndIgnoresInputWhileStopped() {
        List<GazeSample> samples = new ArrayList<>();
        MouseGazeSource source = new MouseGazeSource();
        source.pointerMoved(1, 1);
        source.start(samples::add);
        source.pointerMoved(Double.NaN, 1);
        source.stop();
        source.pointerMoved(2, 2);

        assertThat(samples).isEmpty();
    }
}
