package net.gazeplay.games.rockpaperscissors.logic;

import net.gazeplay.games.rockpaperscissors.logic.HandSignTest.ScriptedRandom;
import net.gazeplay.games.rockpaperscissors.logic.Match.Outcome;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatchTest {

    private static final int ROCK = 0;
    private static final int PAPER = 1;
    private static final int SCISSORS = 2;

    @Test
    void visibleOpponentDrawsItsSignAtEachRound() {
        ScriptedRandom random = new ScriptedRandom(SCISSORS, PAPER);
        Match match = new Match(true, 3, random);
        assertThat(match.newRound()).isEqualTo(HandSign.SCISSORS);
        assertThat(match.opponentSign()).isEqualTo(HandSign.SCISSORS);
        assertThat(match.newRound()).isEqualTo(HandSign.PAPER);
        assertThat(random.bounds).containsExactly(3, 3);
    }

    @Test
    void visibleOpponentOnlyAWinningSignCounts() {
        ScriptedRandom random = new ScriptedRandom(SCISSORS);
        Match match = new Match(true, 3, random);
        match.newRound();

        assertThat(match.choose(HandSign.PAPER)).isEqualTo(Outcome.NOT_A_WIN);
        assertThat(match.choose(HandSign.SCISSORS)).isEqualTo(Outcome.NOT_A_WIN);
        assertThat(match.playerScore()).isZero();
        assertThat(match.choose(HandSign.ROCK)).isEqualTo(Outcome.ROUND_WON);
        assertThat(match.playerScore()).isEqualTo(1);
        assertThat(match.opponentScore()).isZero();
        // The opponent does not draw when the player chooses.
        assertThat(random.bounds).containsExactly(3);
    }

    @Test
    void visibleOpponentTheGameEndsAfterTheRoundsToWin() {
        Match match = new Match(true, 3, new ScriptedRandom(ROCK, ROCK, ROCK));
        match.newRound();
        assertThat(match.choose(HandSign.PAPER)).isEqualTo(Outcome.ROUND_WON);
        match.newRound();
        assertThat(match.choose(HandSign.PAPER)).isEqualTo(Outcome.ROUND_WON);
        match.newRound();
        assertThat(match.choose(HandSign.PAPER)).isEqualTo(Outcome.GAME_WON);
        assertThat(match.playerScore()).isEqualTo(3);
    }

    @Test
    void hiddenOpponentShowsNothingUntilThePlayerChooses() {
        ScriptedRandom random = new ScriptedRandom(PAPER);
        Match match = new Match(false, 2, random);
        assertThat(match.newRound()).isEqualTo(HandSign.UNKNOWN);
        assertThat(random.bounds).isEmpty();

        assertThat(match.choose(HandSign.SCISSORS)).isEqualTo(Outcome.ROUND_WON);
        assertThat(match.opponentSign()).isEqualTo(HandSign.PAPER);
        assertThat(random.bounds).containsExactly(3);
        assertThat(match.newRound()).isEqualTo(HandSign.UNKNOWN);
    }

    @Test
    void hiddenOpponentWinsLossesAndDraws() {
        Match match = new Match(false, 3, new ScriptedRandom(ROCK, PAPER, SCISSORS));
        match.newRound();
        assertThat(match.choose(HandSign.ROCK)).isEqualTo(Outcome.DRAW);
        match.newRound();
        assertThat(match.choose(HandSign.ROCK)).isEqualTo(Outcome.ROUND_LOST);
        match.newRound();
        assertThat(match.choose(HandSign.ROCK)).isEqualTo(Outcome.ROUND_WON);
        assertThat(match.playerScore()).isEqualTo(1);
        assertThat(match.opponentScore()).isEqualTo(1);
    }

    @Test
    void hiddenOpponentEitherSideCanWinTheGame() {
        Match lost = new Match(false, 2, new ScriptedRandom(PAPER, PAPER));
        lost.newRound();
        assertThat(lost.choose(HandSign.ROCK)).isEqualTo(Outcome.ROUND_LOST);
        lost.newRound();
        assertThat(lost.choose(HandSign.ROCK)).isEqualTo(Outcome.GAME_LOST);
        assertThat(lost.opponentScore()).isEqualTo(2);

        Match won = new Match(false, 2, new ScriptedRandom(SCISSORS, PAPER, SCISSORS));
        won.newRound();
        assertThat(won.choose(HandSign.ROCK)).isEqualTo(Outcome.ROUND_WON);
        won.newRound();
        assertThat(won.choose(HandSign.ROCK)).isEqualTo(Outcome.ROUND_LOST);
        won.newRound();
        assertThat(won.choose(HandSign.ROCK)).isEqualTo(Outcome.GAME_WON);
    }

    @Test
    void onlyAWrongVisibleChoiceKeepsTheRoundGoing() {
        for (Outcome outcome : Outcome.values()) {
            assertThat(outcome.endsRound()).isEqualTo(outcome != Outcome.NOT_A_WIN);
        }
    }

    @Test
    void aHiddenGameAlwaysEnds() {
        SplittableRandom random = new SplittableRandom(7);
        for (int game = 0; game < 200; game++) {
            Match match = new Match(false, 5, random);
            Outcome outcome;
            int choices = 0;
            do {
                match.newRound();
                outcome = match.choose(HandSign.playable()[random.nextInt(3)]);
                choices++;
            } while (outcome != Outcome.GAME_WON && outcome != Outcome.GAME_LOST && choices < 10_000);
            assertThat(Math.max(match.playerScore(), match.opponentScore())).isEqualTo(5);
            assertThat(Math.min(match.playerScore(), match.opponentScore())).isLessThan(5);
        }
    }

    @Test
    void rejectsAGameWithoutRounds() {
        assertThatThrownBy(() -> new Match(true, 0, new SplittableRandom(1)))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
