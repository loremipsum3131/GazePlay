package net.gazeplay.games.colors.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GazeAnchorTest {

    @Test
    void theFixationRestartsOnlyOutOfA25PixelSquare() {
        GazeAnchor anchor = new GazeAnchor();
        anchor.enter(100, 100);
        assertThat(anchor.move(124, 76)).isFalse();
        assertThat(anchor.x()).isEqualTo(124);
        assertThat(anchor.y()).isEqualTo(76);
        // 25 px away on one axis: out of the square (strict bounds, as v1).
        assertThat(anchor.move(125, 100)).isTrue();
        // The square now surrounds the new point.
        assertThat(anchor.move(140, 100)).isFalse();
        assertThat(anchor.move(100, 100)).isTrue();
        assertThat(anchor.move(100, 75)).isTrue();
    }

    @Test
    void enteringAgainMovesTheSquare() {
        GazeAnchor anchor = new GazeAnchor();
        anchor.enter(0, 0);
        anchor.enter(300, 300);
        assertThat(anchor.move(310, 310)).isFalse();
        assertThat(anchor.move(10, 10)).isTrue();
    }
}
