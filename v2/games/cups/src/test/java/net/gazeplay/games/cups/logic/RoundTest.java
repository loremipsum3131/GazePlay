package net.gazeplay.games.cups.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoundTest {

    private static Round choosing(int cups, int ballCup) {
        Round round = Round.withBallUnder(cups, ballCup);
        round.shown();
        round.shuffled();
        round.settled();
        return round;
    }

    @Test
    void theBallCupIsTheFirstDraw() {
        ScriptedRandom random = new ScriptedRandom(4);
        assertThat(Round.deal(5, random).ballCup()).isEqualTo(4);
        assertThat(random.exhausted()).isTrue();
    }

    @Test
    void noCupCanBeChosenBeforeThePauseAfterTheShuffle() {
        Round round = Round.withBallUnder(3, 1);
        for (int step = 0; step < 3; step++) {
            for (int cup = 0; cup < 3; cup++) {
                assertThat(round.selectable(cup)).isFalse();
                assertThat(round.choose(cup)).isEqualTo(Round.Choice.IGNORED);
                assertThat(round.isOpen(cup)).isFalse();
            }
            switch (step) {
                case 0 -> round.shown();
                case 1 -> round.shuffled();
                default -> round.settled();
            }
        }
        assertThat(round.phase()).isEqualTo(Round.Phase.CHOOSING);
        assertThat(round.selectable(0)).isTrue();
    }

    @Test
    void aWrongCupOpensAndCannotBeChosenAgain() {
        Round round = choosing(3, 2);
        assertThat(round.choose(0)).isEqualTo(Round.Choice.WRONG);
        assertThat(round.isOpen(0)).isTrue();
        assertThat(round.choose(0)).isEqualTo(Round.Choice.IGNORED);
        assertThat(round.phase()).isEqualTo(Round.Phase.CHOOSING);
        assertThat(round.selectable(1)).isTrue();
    }

    @Test
    void theRightCupWinsAndOpensTheOthersStillClosed() {
        Round round = choosing(5, 3);
        assertThat(round.choose(1)).isEqualTo(Round.Choice.WRONG);
        assertThat(round.choose(3)).isEqualTo(Round.Choice.RIGHT);
        assertThat(round.phase()).isEqualTo(Round.Phase.WON);
        assertThat(round.openedByWin()).containsExactly(0, 2, 4);
        for (int cup = 0; cup < 5; cup++) {
            assertThat(round.isOpen(cup)).isTrue();
            assertThat(round.choose(cup)).isEqualTo(Round.Choice.IGNORED);
        }
    }

    @Test
    void phasesFollowEachOther() {
        Round round = Round.withBallUnder(3, 0);
        assertThatThrownBy(round::settled).isInstanceOf(IllegalStateException.class);
        round.shown();
        assertThatThrownBy(round::shown).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> Round.withBallUnder(3, 3)).isInstanceOf(IllegalArgumentException.class);
    }
}
