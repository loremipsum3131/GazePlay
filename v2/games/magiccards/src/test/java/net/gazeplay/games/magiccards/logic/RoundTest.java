package net.gazeplay.games.magiccards.logic;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoundTest {

    @Test
    void aWrongCardTurnsOnceAndCountsNothing() {
        Round round = Round.withWinner(4, 2);

        assertThat(round.turn(0)).isEqualTo(Round.Turn.WRONG);
        assertThat(round.isTurned(0)).isTrue();
        assertThat(round.won()).isFalse();
        assertThat(round.turn(0)).isEqualTo(Round.Turn.IGNORED);
    }

    @Test
    void theWinningCardEndsTheRound() {
        Round round = Round.withWinner(4, 2);
        round.turn(1);

        assertThat(round.turn(2)).isEqualTo(Round.Turn.RIGHT);
        assertThat(round.won()).isTrue();
        assertThat(round.turn(2)).isEqualTo(Round.Turn.IGNORED);
        assertThat(round.turn(3)).isEqualTo(Round.Turn.IGNORED);
        assertThat(round.isTurned(3)).isFalse();
    }

    @Test
    void theWinnerIsTheFirstDrawAmongAllCards() {
        SplittableRandom expected = new SplittableRandom(7);
        int first = expected.nextInt(9);

        Round round = Round.deal(9, new SplittableRandom(7));

        assertThat(round.winner()).isEqualTo(first);
        assertThat(round.count()).isEqualTo(9);
    }

    @Test
    void everyCardCanWin() {
        boolean[] seen = new boolean[6];
        SplittableRandom random = new SplittableRandom(1);
        for (int i = 0; i < 200; i++) {
            seen[Round.deal(6, random).winner()] = true;
        }
        assertThat(seen).containsOnly(true);
    }

    @Test
    void theWinnerMustBeACard() {
        assertThatThrownBy(() -> Round.withWinner(4, 4)).isInstanceOf(IllegalArgumentException.class);
    }
}
