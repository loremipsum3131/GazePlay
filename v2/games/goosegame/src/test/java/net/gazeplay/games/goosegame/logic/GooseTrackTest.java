package net.gazeplay.games.goosegame.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GooseTrackTest {

    /** Records the game events; pawns move at once. */
    private static final class Recorder implements Square.Game {
        int turns;
        final List<Pawn> winners = new ArrayList<>();
        final List<String> messages = new ArrayList<>();

        @Override
        public void endOfTurn() {
            turns++;
        }

        @Override
        public void winner(Pawn pawn) {
            winners.add(pawn);
        }

        @Override
        public void message(String key, Object... values) {
            messages.add(key);
        }

        @Override
        public void movementSound() {
            // Silent.
        }
    }

    private final Recorder game = new Recorder();
    private final GooseTrack track = new GooseTrack(0, 0, 1, game);

    private Pawn pawn(int number) {
        Pawn pawn = new Pawn(number, track.first());
        pawn.setMover(new Pawn.Mover() {
            @Override
            public void moveTo(Square square, boolean first, Runnable then) {
                then.run();
            }

            @Override
            public void place(Square square) {
                // Nothing to show.
            }
        });
        return pawn;
    }

    @Test
    void aPlainThrowMovesAndEndsTheTurn() {
        Pawn pawn = pawn(1);
        pawn.move(4);
        assertThat(pawn.currentSquare().number()).isEqualTo(4);
        assertThat(game.turns).isEqualTo(1);
    }

    @Test
    void aGooseRepeatsTheThrow() {
        Pawn pawn = pawn(1);
        // 5 is a goose: 5 more squares, to 10.
        pawn.move(5);
        assertThat(pawn.currentSquare().number()).isEqualTo(10);
        assertThat(game.messages).containsExactly("message.repeat");
        assertThat(game.turns).isEqualTo(1);
    }

    @Test
    void theBridgeLeadsToSquare32() {
        Pawn pawn = pawn(1);
        pawn.move(7);
        assertThat(pawn.currentSquare().number()).isEqualTo(32);
        assertThat(game.messages).containsExactly("message.bridge");
    }

    @Test
    void theInnPutsThePawnToSleepAndTheWellHoldsItUntilAnotherPasses() {
        Pawn first = pawn(1);
        first.move(6);
        first.move(6);
        first.move(7);
        assertThat(first.currentSquare().number()).isEqualTo(19);
        assertThat(first.turnsLeftToSkip()).isEqualTo(2);
        assertThat(first.isSleeping()).isTrue();
        assertThat(first.isSleeping()).isTrue();
        assertThat(first.isSleeping()).isFalse();
        first.move(12);
        assertThat(first.currentSquare().number()).isEqualTo(31);
        assertThat(first.isStuck()).isTrue();

        Pawn second = pawn(2);
        second.move(11);
        second.move(11);
        second.move(11);
        assertThat(second.currentSquare().number()).isEqualTo(33);
        assertThat(first.isStuck()).isFalse();
        assertThat(game.messages).contains("message.well", "message.freed");
    }

    @Test
    void thePawnBouncesBackFromTheLastSquareAndWinsOnIt() {
        Pawn pawn = pawn(1);
        for (int throwResult : new int[] {12, 11, 12, 12, 12}) {
            pawn.move(throwResult);
        }
        assertThat(pawn.currentSquare().number()).isEqualTo(59);
        // 59 + 5 = 64: up to 63, then back to 62.
        pawn.move(5);
        assertThat(pawn.currentSquare().number()).isEqualTo(62);
        assertThat(game.winners).isEmpty();
        pawn.move(1);
        assertThat(game.winners).containsExactly(pawn);
    }

    @Test
    void deathSendsThePawnBackToTheStart() {
        Pawn pawn = pawn(1);
        for (int throwResult : new int[] {12, 11, 12, 12, 11}) {
            pawn.move(throwResult);
        }
        assertThat(pawn.currentSquare().number()).isZero();
        assertThat(game.messages).containsExactly("message.restart");
    }

    @Test
    void messagesTakeTheirValuesInTurn() {
        assertThat(net.gazeplay.games.goosegame.GooseGameAccess.fill("Player %d freed player %d", 2, 1))
            .isEqualTo("Player 2 freed player 1");
        assertThat(net.gazeplay.games.goosegame.GooseGameAccess.fill("Repeat last throw!")).isEqualTo("Repeat last throw!");
    }
}
