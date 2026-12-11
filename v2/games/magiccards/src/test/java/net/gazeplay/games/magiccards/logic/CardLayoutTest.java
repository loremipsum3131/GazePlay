package net.gazeplay.games.magiccards.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class CardLayoutTest {

    private static final double EPSILON = 1e-9;

    @Test
    void cardsFillNinetyPercentOfTheHeightWithAThreeToFourRatio() {
        CardLayout layout = new CardLayout(1280, 800, 2, 3);

        assertThat(layout.cardHeight()).isCloseTo(360, within(EPSILON));
        assertThat(layout.cardWidth()).isCloseTo(270, within(EPSILON));
    }

    @Test
    void cardsAreSpreadAsInV1() {
        CardLayout layout = new CardLayout(1280, 800, 2, 3);
        // v1: width = 1280 / 3 - 270; x = width / 2 + (width + 270) * column; y = 15 + (30 + 360) * line.
        double spacing = 1280.0 / 3 - 270;

        assertThat(layout.home(0, 0)).isEqualTo(new Box(spacing / 2, 15, 270, 360));
        Box last = layout.home(1, 2);
        assertThat(last.x()).isCloseTo(spacing / 2 + (spacing + 270) * 2, within(EPSILON));
        assertThat(last.y()).isCloseTo(15 + 390, within(EPSILON));
        // The cards are centred in their columns.
        assertThat(last.x() + last.width() / 2).isCloseTo(1280.0 * 5 / 6, within(EPSILON));
    }

    @Test
    void aCardUnderTheGazeGrowsByTenPercentAroundItsCentre() {
        Box home = new Box(100, 50, 200, 300);

        Box hovered = CardLayout.hovered(home);

        // v1 zoomFactor is the float 1.1f.
        assertThat(hovered.width()).isEqualTo(200 * (double) 1.1f);
        assertThat(hovered.height()).isEqualTo(300 * (double) 1.1f);
        assertThat(hovered.x() + hovered.width() / 2).isCloseTo(200, within(EPSILON));
        assertThat(hovered.y() + hovered.height() / 2).isCloseTo(200, within(EPSILON));
    }

    @Test
    void theWinnerDoublesItsCurrentSizeInTheMiddleOfTheArea() {
        CardLayout layout = new CardLayout(1280, 800, 2, 2);

        Box revealed = layout.revealed(220, 330);

        assertThat(revealed).isEqualTo(new Box((1280 - 440) / 2.0, (800 - 660) / 2.0, 440, 660));
    }

    @Test
    void theGaugeIsASquareOfNinetyPercentOfTheWidth() {
        Box gauge = CardLayout.gauge(new Box(100, 50, 200, 300));

        assertThat(gauge.x()).isCloseTo(110, within(EPSILON));
        assertThat(gauge.y()).isCloseTo(110, within(EPSILON));
        assertThat(gauge.width()).isCloseTo(180, within(EPSILON));
        assertThat(gauge.height()).isCloseTo(180, within(EPSILON));
    }

    @Test
    void anEmptyGridIsRejected() {
        assertThatThrownBy(() -> new CardLayout(1280, 800, 0, 2)).isInstanceOf(IllegalArgumentException.class);
    }
}
