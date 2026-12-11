package net.gazeplay.games.dice.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DiceLayoutTest {

    @Test
    void aDieTakesThirtyPercentOfItsColumnAtMostAQuarterOfTheHeight() {
        // 6 dice on 1920 px: 1920 / 6 * 0.6 / 2 = 96.
        assertThat(DiceLayout.dieHalfEdge(1920, 1080, 6)).isEqualTo(96f);
        // 1 die: 1920 * 0.6 / 2 = 576 > 1080 / 4.
        assertThat(DiceLayout.dieHalfEdge(1920, 1080, 1)).isEqualTo(270f);
        assertThat(DiceLayout.gap(1920, 6)).isCloseTo(128, within(1e-9));
    }

    @Test
    void theButtonIsASixthOfTheHeightCentredAtTheBottom() {
        assertThat(DiceLayout.buttonSize(1080)).isEqualTo(180);
        assertThat(DiceLayout.buttonX(1920, 1080)).isEqualTo(870);
        assertThat(DiceLayout.buttonY(1080)).isCloseTo(864, within(1e-9));
    }

    @Test
    void theTotalIsNearTheTop() {
        assertThat(DiceLayout.totalBaseline(1000)).isEqualTo(200);
        assertThat(DiceLayout.totalFontSize(1000)).isEqualTo(250);
    }
}
