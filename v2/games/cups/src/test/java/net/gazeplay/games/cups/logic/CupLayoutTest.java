package net.gazeplay.games.cups.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CupLayoutTest {

    @Test
    void threeCupsOnAWideScreen() {
        CupLayout layout = new CupLayout(1280, 800, 3);
        assertThat(layout.cupHeight()).isCloseTo(266.667, within(0.001));
        assertThat(layout.cupWidth()).isCloseTo(177.778, within(0.001));
        // Cells of 426.67 x 266.67, cups centred and truncated to whole pixels (v1 java.awt.Point).
        assertThat(layout.x(0)).isEqualTo(124);
        assertThat(layout.x(1)).isEqualTo(551);
        assertThat(layout.x(2)).isEqualTo(977);
        assertThat(layout.y(0)).isZero();
        assertThat(layout.y(1)).isEqualTo(266);
        assertThat(layout.y(2)).isEqualTo(533);
    }

    @Test
    void fiveCups() {
        CupLayout layout = new CupLayout(1920, 1080, 5);
        assertThat(layout.cupHeight()).isEqualTo(216);
        assertThat(layout.cupWidth()).isEqualTo(144);
        assertThat(layout.x(0)).isEqualTo(120);
        assertThat(layout.x(4)).isEqualTo(4 * 384 + 120);
        assertThat(layout.y(2)).isEqualTo(432);
    }

    @Test
    void theBallLiesNearTheRimInTheMiddleOfItsCup() {
        CupLayout layout = new CupLayout(1920, 1080, 5);
        assertThat(layout.ballX(120)).isEqualTo(192);
        assertThat(layout.ballY(432)).isEqualTo(432 + 216 - 40);
        assertThat(CupLayout.LIFT).isEqualTo(160);
    }
}
