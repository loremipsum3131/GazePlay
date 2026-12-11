package net.gazeplay.games.memory.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class CardLayoutTest {

    @Test
    void cardsFillNinetyPercentOfTheHeightWithAThreeToFourRatio() {
        // 1000 x 800, 2 lines x 3 columns: cards 360 high, 270 wide.
        CardLayout layout = CardLayout.of(1000, 800, new Grid(2, 3), CardLayout.GAP);
        assertThat(layout.cardHeight()).isCloseTo(360, within(1e-9));
        assertThat(layout.cardWidth()).isCloseTo(270, within(1e-9));
        // v1: width / columns - cardWidth between cards, half of it on each side.
        double spacing = 1000.0 / 3 - 270;
        assertThat(layout.x(0)).isCloseTo(spacing / 2, within(1e-9));
        assertThat(layout.x(2)).isCloseTo(spacing / 2 + 2 * (spacing + 270), within(1e-9));
        assertThat(layout.x(2) + 270 + spacing / 2).isCloseTo(1000, within(1e-9));
        assertThat(layout.y(0)).isEqualTo(15);
        assertThat(layout.y(1)).isEqualTo(15 + 30 + 360);
    }

    @Test
    void theGapIsGivenByTheBoard() {
        CardLayout layout = CardLayout.of(1000, 900, new Grid(3, 4), CardLayout.SMALL_GAP);
        assertThat(layout.y(2)).isEqualTo(5 + 2 * (10 + 270));
    }

    @Test
    void aGridHasAnEvenNumberOfCards() {
        assertThat(new Grid(3, 4).pairs()).isEqualTo(6);
        assertThatThrownBy(() -> new Grid(3, 3)).isInstanceOf(IllegalArgumentException.class);
    }
}
