package net.gazeplay.games.horses.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TrackTest {

    /** Records the game events; pawns move at once. */
    private static final class Recorder implements Square.Game {
        int turns;
        final List<Pawn> winners = new ArrayList<>();

        @Override
        public void endOfTurn() {
            turns++;
        }

        @Override
        public void win(Pawn pawn) {
            winners.add(pawn);
        }
    }

    private static Pawn pawn(Track track, Team team, List<Team> sentHome) {
        Pawn pawn = new Pawn(team, track.startSquare(team));
        pawn.setMover(new Pawn.Mover() {
            @Override
            public void moveTo(double x, double y, Runnable then) {
                then.run();
            }

            @Override
            public void backToStart() {
                sentHome.add(team);
            }
        });
        return pawn;
    }

    private static int distance(Square from, Square to) {
        int steps = 0;
        for (Square square = from; !java.util.Objects.equals(square, to); square = square.next()) {
            steps++;
            assertThat(steps).isLessThan(100);
        }
        return steps;
    }

    @Test
    void theCommonTrackIsALoopThroughTheFourStartSquares() {
        Recorder game = new Recorder();
        Track track = new Track(Boards.of(Boards.Kind.SIMPLIFIED), 100, 0, 900, game);
        Square start = track.startSquare(Team.BLUE);
        assertThat(distance(start, track.startSquare(Team.RED))).isEqualTo(8);
        assertThat(distance(start, start.previous().previous())).isEqualTo(30);
        assertThat(track.spawnPoints(Team.GREEN)).hasSize(1);
        // Scaled from the 1080 px picture to 900 px, then moved by the offset.
        assertThat(start.x()).isEqualTo(100 + 660 * 900 / 1080.0);
        Track classic = new Track(Boards.of(Boards.Kind.CLASSIC), 0, 0, 1080, game);
        assertThat(classic.spawnPoints(Team.RED)).hasSize(4);
        assertThat(distance(classic.startSquare(Team.BLUE), classic.startSquare(Team.RED))).isEqualTo(14);
    }

    @Test
    void aPawnEntersMovesAndSendsAnOpponentHome() {
        Recorder game = new Recorder();
        Track track = new Track(Boards.of(Boards.Kind.SIMPLIFIED), 0, 0, 1080, game);
        List<Team> sentHome = new ArrayList<>();
        Pawn blue = pawn(track, Team.BLUE, sentHome);
        Pawn red = pawn(track, Team.RED, sentHome);
        assertThat(blue.isOnTrack()).isFalse();
        blue.spawn();
        assertThat(blue.currentSquare()).isSameAs(track.startSquare(Team.BLUE));
        assertThat(game.turns).isEqualTo(1);
        blue.move(3);
        Square blueSquare = blue.currentSquare();
        assertThat(distance(track.startSquare(Team.BLUE), blueSquare)).isEqualTo(3);
        assertThat(blueSquare.isOccupied()).isTrue();

        // Red comes round the loop and lands on blue: blue goes home.
        red.spawn();
        int toBlue = distance(track.startSquare(Team.RED), blueSquare);
        while (toBlue > 6) {
            red.move(6);
            toBlue -= 6;
        }
        red.move(toBlue);
        assertThat(red.currentSquare()).isSameAs(blueSquare);
        assertThat(sentHome).containsExactly(Team.BLUE);
        assertThat(blue.isOnTrack()).isFalse();
    }

    @Test
    void theFinalPathNeedsTheExactNumbersThenTheCentreWins() {
        Recorder game = new Recorder();
        Track track = new Track(Boards.of(Boards.Kind.SIMPLIFIED), 0, 0, 1080, game);
        Pawn blue = pawn(track, Team.BLUE, new ArrayList<>());
        blue.spawn();
        // From its start square, the blue door (the square before) is 31 steps away round the loop.
        int toDoor = distance(track.startSquare(Team.BLUE), track.startSquare(Team.BLUE).previous());
        assertThat(toDoor).isEqualTo(31);
        while (toDoor > 6) {
            blue.move(6);
            toDoor -= 6;
        }
        blue.move(toDoor + 1);
        Square first = blue.currentSquare();
        assertThat(first).isNotSameAs(track.startSquare(Team.BLUE).previous());
        // Square n of the final path is left only with an n: a 1, then a 2, then a 3 to the centre.
        assertThat(blue.canMove(2)).isFalse();
        assertThat(blue.canMove(1)).isTrue();
        blue.move(1);
        assertThat(blue.canMove(1)).isFalse();
        assertThat(blue.canMove(2)).isTrue();
        blue.move(2);
        assertThat(game.winners).isEmpty();
        assertThat(blue.canMove(3)).isTrue();
        blue.move(3);
        assertThat(game.winners).containsExactly(blue);
    }
}
