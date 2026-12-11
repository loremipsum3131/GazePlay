package net.gazeplay.gaze;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GazeSampleTest {

    @Test
    void validSampleNeedsFiniteCoordinates() {
        assertThatThrownBy(() -> GazeSample.at(Double.NaN, 1, 0, "mouse")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GazeSample.at(1, Double.POSITIVE_INFINITY, 0, "mouse"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void invalidSampleHasNoPosition() {
        GazeSample sample = GazeSample.invalid(5, "tobii");

        assertThat(sample.valid()).isFalse();
        assertThat(sample.screenX()).isNaN();
    }
}
