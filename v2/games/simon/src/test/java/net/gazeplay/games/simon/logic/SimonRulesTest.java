package net.gazeplay.games.simon.logic;

import net.gazeplay.games.simon.logic.SimonRules.Mode;
import net.gazeplay.games.simon.logic.SimonRules.Result;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimonRulesTest {

    private static final List<Pad> PADS = List.of(Pad.RED, Pad.GREEN, Pad.YELLOW, Pad.BLUE);

    @Test
    void classicStartsWithOneRandomPad() {
        SimonRules rules = new SimonRules(Mode.CLASSIC, 10, new Random(1));
        assertThat(rules.sequence()).hasSize(1);
        assertThat(rules.expectedNotes()).isEqualTo(1);
    }

    @Test
    void aRightTurnAddsAPadAndKeepsTheSequence() {
        SimonRules rules = new SimonRules(Mode.CLASSIC, 10, new Random(2));
        List<Pad> first = rules.sequence();

        Optional<Result> result = rules.play(first.getFirst());

        assertThat(result).contains(new Result(true, false));
        assertThat(rules.sequence()).hasSize(2).startsWith(first.getFirst());
        assertThat(rules.enteredNotes()).isZero();
    }

    @Test
    void aWrongNoteIsOnlyNoticedOnceTheSequenceIsComplete() {
        SimonRules rules = new SimonRules(Mode.CLASSIC, 10, new Random(3));
        rules.play(rules.sequence().getFirst());
        List<Pad> sequence = rules.sequence();

        assertThat(rules.play(other(sequence.getFirst()))).isEmpty();
        assertThat(rules.enteredNotes()).isEqualTo(1);
        assertThat(rules.play(sequence.get(1))).contains(new Result(false, false));

        assertThat(rules.sequence()).isEqualTo(sequence);
        assertThat(rules.enteredNotes()).isZero();
    }

    @Test
    void aloneTheGameEndsWhenTheSequenceReachesTheLimit() {
        SimonRules rules = new SimonRules(Mode.CLASSIC, 10, new Random(4));
        for (int turn = 1; turn < 9; turn++) {
            assertThat(playSequence(rules)).isEqualTo(new Result(true, false));
        }
        assertThat(rules.sequence()).hasSize(9);
        // v1: the right turn on 9 notes makes the sequence 10 notes long, which ends the game at once.
        assertThat(playSequence(rules)).isEqualTo(new Result(true, true));
    }

    @Test
    void wrongTurnsNeverEndAGameAlone() {
        SimonRules rules = new SimonRules(Mode.CLASSIC, 10, new Random(5));
        for (int turn = 0; turn < 50; turn++) {
            assertThat(rules.play(other(rules.sequence().getFirst()))).contains(new Result(false, false));
        }
        assertThat(rules.sequence()).hasSize(1);
    }

    @Test
    void drawsUseAllPads() {
        SimonRules rules = new SimonRules(Mode.CLASSIC, 33, new Random(6));
        for (int turn = 1; turn < 32; turn++) {
            playSequence(rules);
        }
        assertThat(new HashSet<>(rules.sequence())).containsExactlyInAnyOrder(Pad.values());
    }

    @Test
    void copyModeStartsEmptyAndAddsThePlayersNote() {
        SimonRules rules = new SimonRules(Mode.COPY, 33, new Random(7));
        assertThat(rules.sequence()).isEmpty();
        assertThat(rules.expectedNotes()).isEqualTo(1);

        assertThat(rules.play(Pad.BLUE)).contains(new Result(true, false));
        assertThat(rules.sequence()).containsExactly(Pad.BLUE);
        assertThat(rules.expectedNotes()).isEqualTo(2);

        assertThat(rules.play(Pad.BLUE)).isEmpty();
        assertThat(rules.play(Pad.RED)).contains(new Result(true, false));
        assertThat(rules.sequence()).containsExactly(Pad.BLUE, Pad.RED);
        assertThat(rules.expectedNotes()).isEqualTo(3);
    }

    @Test
    void copyModeRejectsAWrongSequenceWhateverTheNewNote() {
        SimonRules rules = new SimonRules(Mode.COPY, 33, new Random(8));
        rules.play(Pad.GREEN);

        assertThat(rules.play(Pad.YELLOW)).isEmpty();
        assertThat(rules.play(Pad.GREEN)).contains(new Result(false, false));

        assertThat(rules.sequence()).containsExactly(Pad.GREEN);
        assertThat(rules.expectedNotes()).isEqualTo(2);
    }

    @Test
    void copyModeEndsAtThirtyThreeNotes() {
        SimonRules rules = new SimonRules(Mode.COPY, 33, new Random(9));
        for (int length = 0; length < 32; length++) {
            assertThat(copyTurn(rules, PADS.get(length % PADS.size()))).isEqualTo(new Result(true, false));
        }
        assertThat(copyTurn(rules, Pad.RED)).isEqualTo(new Result(true, true));
        assertThat(rules.sequence()).hasSize(33);
    }

    @Test
    void multiplayerPlayersTakeTurnsOnTheSameSequence() {
        SimonRules rules = new SimonRules(Mode.MULTIPLAYER, 33, new Random(10));
        assertThat(rules.currentPlayer()).isEqualTo(1);

        assertThat(playSequence(rules)).isEqualTo(new Result(true, false));
        assertThat(rules.currentPlayer()).isEqualTo(2);
        assertThat(rules.sequence()).hasSize(2);

        assertThat(playSequence(rules)).isEqualTo(new Result(true, false));
        assertThat(rules.currentPlayer()).isEqualTo(1);
        assertThat(rules.sequence()).hasSize(3);
    }

    @Test
    void multiplayerAWrongTurnEliminatesItsPlayerAndTheOtherGoesOnAlone() {
        SimonRules rules = new SimonRules(Mode.MULTIPLAYER, 33, new Random(11));
        List<Pad> sequence = rules.sequence();

        assertThat(rules.play(other(sequence.getFirst()))).contains(new Result(false, false));
        assertThat(rules.isIn(1)).isFalse();
        assertThat(rules.isIn(2)).isTrue();
        assertThat(rules.currentPlayer()).isEqualTo(2);
        assertThat(rules.sequence()).isEqualTo(sequence);

        assertThat(playSequence(rules)).isEqualTo(new Result(true, false));
        assertThat(rules.currentPlayer()).isEqualTo(2);
        assertThat(playSequence(rules)).isEqualTo(new Result(true, false));
        assertThat(rules.currentPlayer()).isEqualTo(2);

        assertThat(rules.play(other(rules.sequence().getFirst()))).isEmpty();
        assertThat(rules.play(Pad.RED)).isEmpty();
        assertThat(rules.play(Pad.RED)).contains(new Result(false, true));
        assertThat(rules.currentPlayer()).isZero();
    }

    @Test
    void multiplayerPlayerTwoEliminatedFirstHandsBackToPlayerOne() {
        SimonRules rules = new SimonRules(Mode.MULTIPLAYER, 33, new Random(12));
        playSequence(rules);
        assertThat(rules.currentPlayer()).isEqualTo(2);

        rules.play(other(rules.sequence().getFirst()));
        assertThat(rules.play(rules.sequence().get(1))).contains(new Result(false, false));
        assertThat(rules.isIn(2)).isFalse();
        assertThat(rules.currentPlayer()).isEqualTo(1);
        assertThat(playSequence(rules)).isEqualTo(new Result(true, false));
        assertThat(rules.currentPlayer()).isEqualTo(1);
    }

    @Test
    void multiplayerNeverEndsAtTheNoteLimit() {
        SimonRules rules = new SimonRules(Mode.MULTIPLAYER, 33, new Random(13));
        for (int turn = 0; turn < 40; turn++) {
            assertThat(playSequence(rules)).isEqualTo(new Result(true, false));
        }
        assertThat(rules.sequence()).hasSize(41);
    }

    @Test
    void sameSeedSameSequence() {
        SimonRules first = new SimonRules(Mode.CLASSIC, 33, new Random(14));
        SimonRules second = new SimonRules(Mode.CLASSIC, 33, new Random(14));
        for (int turn = 0; turn < 10; turn++) {
            playSequence(first);
            playSequence(second);
        }
        assertThat(first.sequence()).isEqualTo(second.sequence());
    }

    @Test
    void rejectsATooSmallLimit() {
        assertThatThrownBy(() -> new SimonRules(Mode.CLASSIC, 1, new Random(0)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    private static Result playSequence(SimonRules rules) {
        Optional<Result> result = Optional.empty();
        for (Pad pad : rules.sequence()) {
            assertThat(result).isEmpty();
            result = rules.play(pad);
        }
        return result.orElseThrow();
    }

    private static Result copyTurn(SimonRules rules, Pad added) {
        for (Pad pad : rules.sequence()) {
            assertThat(rules.play(pad)).isEmpty();
        }
        return rules.play(added).orElseThrow();
    }

    private static Pad other(Pad pad) {
        return switch (pad) {
            case RED -> Pad.GREEN;
            case GREEN -> Pad.YELLOW;
            case YELLOW -> Pad.BLUE;
            case BLUE -> Pad.RED;
        };
    }
}
