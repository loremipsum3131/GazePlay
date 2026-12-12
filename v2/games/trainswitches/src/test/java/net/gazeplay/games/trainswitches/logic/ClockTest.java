package net.gazeplay.games.trainswitches.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClockTest {

    @Test
    void theStopwatchShowsOneSecondAtTheEndOfTheCountdown() {
        assertThat(Clock.stopwatchSeconds(4999)).isEqualTo(-1);
        assertThat(Clock.stopwatchSeconds(5000)).isEqualTo(1);
        assertThat(Clock.stopwatchSeconds(5999)).isEqualTo(1);
        assertThat(Clock.stopwatchSeconds(6000)).isEqualTo(2);
    }

    @Test
    void theStopwatchTextHasMinutesAndTwoDigitSeconds() {
        assertThat(Clock.stopwatchText(1)).isEqualTo("0:01");
        assertThat(Clock.stopwatchText(59)).isEqualTo("0:59");
        assertThat(Clock.stopwatchText(60)).isEqualTo("1:00");
        assertThat(Clock.stopwatchText(754)).isEqualTo("12:34");
    }

    @Test
    void theLocomotiveKeepsItsFirstPictureForTwoTicksThenAlternates() {
        assertThat(Clock.locoPicture(0)).isZero();
        assertThat(Clock.locoPicture(599)).isZero();
        assertThat(Clock.locoPicture(600)).isEqualTo(1);
        assertThat(Clock.locoPicture(900)).isZero();
        assertThat(Clock.locoPicture(1200)).isEqualTo(1);
    }

    @Test
    void geometryKeepsTheV1Margins() {
        assertThat(Geometry.x(0, 1280, 5)).isEqualTo(100);
        assertThat(Geometry.x(5, 1280, 5)).isEqualTo(1280);
        assertThat(Geometry.y(1, 800, 3)).isEqualTo(100 + 700 / 3.0);
        assertThat(Geometry.reaches(150, 50, 100, 100)).isTrue();
        assertThat(Geometry.reaches(150.5, 50, 100, 100)).isFalse();
    }

    @Test
    void curveEndsAreAQuarterOfACellAway() {
        assertThat(Direction.UP.curveDy()).isEqualTo(-0.25);
        assertThat(Direction.LEFT.curveDx()).isEqualTo(-0.25);
        assertThat(Direction.RIGHT.curveDy()).isZero();
    }
}
