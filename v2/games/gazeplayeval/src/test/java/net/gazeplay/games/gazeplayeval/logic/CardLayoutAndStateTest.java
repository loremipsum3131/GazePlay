package net.gazeplay.games.gazeplayeval.logic;

import org.junit.jupiter.api.Test;

import static net.gazeplay.games.gazeplayeval.logic.CardState.Gauge.NONE;
import static net.gazeplay.games.gazeplayeval.logic.CardState.Gauge.START;
import static net.gazeplay.games.gazeplayeval.logic.CardState.Gauge.STOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CardLayoutAndStateTest {

    @Test
    void putsThePicturesSideBySide() {
        assertThat(CardLayout.boxes(1600, 1000, false)).containsExactly(
            new CardLayout.Box(25, 0, 750, 900),
            new CardLayout.Box(825, 0, 750, 900));
    }

    @Test
    void putsThePicturesOneAboveTheOtherInColumns() {
        assertThat(CardLayout.boxes(1600, 1000, true)).containsExactly(
            new CardLayout.Box(750, 50, 375, 450),
            new CardLayout.Box(750, 500, 375, 450));
    }

    @Test
    void refusesAnEmptyArea() {
        assertThatThrownBy(() -> CardLayout.boxes(0, 800, false)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aPictureIsSeenInHalfASecondThenIgnoresTheGaze() {
        CardState card = new CardState();

        assertThat(card.entered()).isEqualTo(START);
        assertThat(card.gaugeLength()).isEqualTo(CardState.SEE);
        assertThat(card.gaugeFull()).isEqualTo(CardState.Done.SEEN);

        assertThat(card.exited()).isEqualTo(NONE);
        assertThat(card.entered()).isEqualTo(NONE);
        assertThat(card.moved()).isEqualTo(NONE);
    }

    @Test
    void theExitStopsTheGaugeAndTheNextEntryRestartsIt() {
        CardState card = new CardState();

        assertThat(card.entered()).isEqualTo(START);
        assertThat(card.moved()).isEqualTo(NONE);
        assertThat(card.exited()).isEqualTo(STOP);
        assertThat(card.moved()).isEqualTo(START);
    }

    @Test
    void onceListenedToAgainTheGazeAlreadyThereStartsAtItsNextMove() {
        CardState card = new CardState();
        card.entered();
        card.gaugeFull();
        card.ignore();

        card.listen();

        assertThat(card.moved()).isEqualTo(START);
        assertThat(card.gaugeLength()).isEqualTo(CardState.CHOOSE);
        assertThat(card.gaugeFull()).isEqualTo(CardState.Done.CHOSEN);
        assertThat(card.chosen()).isTrue();
        card.listen();
        assertThat(card.entered()).isEqualTo(NONE);
        assertThat(card.moved()).isEqualTo(NONE);
    }
}
