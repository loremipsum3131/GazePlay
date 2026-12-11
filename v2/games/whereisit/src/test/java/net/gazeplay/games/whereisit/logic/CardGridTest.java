package net.gazeplay.games.whereisit.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class CardGridTest {

    @Test
    void cardsShareTheUpperNinetyPercentRowByRow() {
        CardGrid grid = new CardGrid(2, 3, 1200, 800);
        assertThat(grid.cards()).isEqualTo(6);
        assertThat(grid.cardWidth()).isEqualTo(400);
        assertThat(grid.cardHeight()).isCloseTo(360, within(1e-9));
        assertThat(grid.x(0)).isZero();
        assertThat(grid.x(2)).isEqualTo(800);
        assertThat(grid.y(2)).isZero();
        assertThat(grid.x(3)).isZero();
        assertThat(grid.y(3)).isCloseTo(360, within(1e-9));
        assertThat(grid.x(5)).isEqualTo(800);
    }

    @Test
    void theFoundCardCoversTheScreenFromItsCentre() {
        CardGrid grid = new CardGrid(2, 2, 1000, 800);
        // Cards of 500 x 360: the larger ratio covers the screen.
        assertThat(grid.zoom()).isCloseTo(800 / 360.0, within(1e-9));
        assertThat(grid.zoomShiftX(3)).isEqualTo(-500 + 250);
        assertThat(grid.zoomShiftY(3)).isCloseTo(-360 + 220, within(1e-9));
        assertThat(grid.zoomShiftX(0)).isEqualTo(250);
    }

    @Test
    void theQuestionIsPlacedWithItsDefaultFontMeasures() {
        CardGrid grid = new CardGrid(1, 2, 1000, 800);
        assertThat(grid.questionX(100)).isEqualTo(300);
        assertThat(grid.questionY(20)).isEqualTo(390);
        // Baseline at 90 % of the height plus three measured heights.
        assertThat(grid.questionY(20) + grid.questionDrop(20)).isCloseTo(720 + 60, within(1e-9));
    }

    @Test
    void anEmptyGridIsRefused() {
        assertThatThrownBy(() -> new CardGrid(0, 2, 100, 100)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CardGrid(1, 2, 0, 100)).isInstanceOf(IllegalArgumentException.class);
    }
}
