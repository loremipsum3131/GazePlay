package net.gazeplay.games.rushhour.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GazeExitTest {

    // A horizontal car of 200 x 100 at (100, 300), a vertical one of 100 x 300 at (400, 100).

    @Test
    void leavingAHorizontalCarByAnEndPushesItThatWay() {
        assertThat(GazeExit.way(true, 100, 300, 200, 100, 310, 350)).isEqualTo(1);
        assertThat(GazeExit.way(true, 100, 300, 200, 100, 90, 350)).isEqualTo(-1);
        assertThat(GazeExit.way(true, 100, 300, 200, 100, 1000, 301)).isEqualTo(1);
    }

    @Test
    void leavingAVerticalCarByAnEndPushesItThatWay() {
        assertThat(GazeExit.way(false, 400, 100, 100, 300, 450, 410)).isEqualTo(1);
        assertThat(GazeExit.way(false, 400, 100, 100, 300, 450, 90)).isEqualTo(-1);
    }

    @Test
    void leavingByASideOrACornerReleasesTheCar() {
        assertThat(GazeExit.way(true, 100, 300, 200, 100, 200, 290)).isZero();
        assertThat(GazeExit.way(true, 100, 300, 200, 100, 200, 410)).isZero();
        // On the line of a side: not strictly level with the car (v1 strict comparisons).
        assertThat(GazeExit.way(true, 100, 300, 200, 100, 310, 300)).isZero();
        assertThat(GazeExit.way(true, 100, 300, 200, 100, 310, 400)).isZero();
        assertThat(GazeExit.way(false, 400, 100, 100, 300, 390, 50)).isZero();
        assertThat(GazeExit.way(false, 400, 100, 100, 300, 510, 450)).isZero();
    }

    @Test
    void aLostGazeReleasesTheCar() {
        assertThat(GazeExit.way(true, 100, 300, 200, 100, Double.NaN, Double.NaN)).isZero();
        assertThat(GazeExit.way(false, 400, 100, 100, 300, Double.NaN, Double.NaN)).isZero();
    }
}
