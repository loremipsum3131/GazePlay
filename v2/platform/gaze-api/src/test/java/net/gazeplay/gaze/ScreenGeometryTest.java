package net.gazeplay.gaze;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GAZE-COMPAT invariant 1: ratio to pixels, with the offset of the current screen. */
class ScreenGeometryTest {

    @Test
    void convertsRatiosOnPrimaryScreen() {
        ScreenGeometry screen = new ScreenGeometry(0, 0, 1920, 1080);

        GazeSample sample = screen.sampleFromRatios(0.5, 0.25, 42, "tobii");

        assertThat(sample.screenX()).isEqualTo(960);
        assertThat(sample.screenY()).isEqualTo(270);
        assertThat(sample.timestampNanos()).isEqualTo(42);
        assertThat(sample.valid()).isTrue();
    }

    @Test
    void addsTheOffsetOfASecondaryScreen() {
        ScreenGeometry rightScreen = new ScreenGeometry(1920, 0, 2560, 1440);
        ScreenGeometry leftScreen = new ScreenGeometry(-1280, 200, 1280, 1024);

        assertThat(rightScreen.xFromRatio(0)).isEqualTo(1920);
        assertThat(rightScreen.xFromRatio(1)).isEqualTo(4480);
        assertThat(leftScreen.xFromRatio(0.5)).isEqualTo(-640);
        assertThat(leftScreen.yFromRatio(1)).isEqualTo(1224);
    }

    @Test
    void rejectsEmptyScreens() {
        assertThatThrownBy(() -> new ScreenGeometry(0, 0, 0, 1080)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ScreenGeometry(0, 0, 1920, Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }
}
