package net.gazeplay.games.horses.logic;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The squares of a board on the screen (v1 {@code Horses.launch}): the common loop, each team's final path to the
 * centre, the start squares and the places of the pawns off the track.
 */
public final class Track {

    private final Map<Team, Square> startSquares = new EnumMap<>(Team.class);
    private final Map<Team, List<double[]>> spawnPoints = new EnumMap<>(Team.class);
    private final Square centre;

    /**
     * Builds the track of {@code board} drawn as a square of side {@code imageSize} whose corner is
     * ({@code xOffset}, {@code yOffset}).
     */
    public Track(Boards.Board board, double xOffset, double yOffset, double imageSize, Square.Game game) {
        double scale = imageSize / board.imageHeight();
        double cell = imageSize / board.elementsPerSide();
        centre = new Square.Finish(xOffset + imageSize / 2, yOffset + imageSize / 2, game);
        Square loopBack = null;
        Square previousCommon = null;
        Team[] teams = Team.values();
        for (int t = 0; t < teams.length; t++) {
            Team team = teams[t];
            Boards.TeamPath path = board.teams().get(t);

            Square firstFromFinal = null;
            Square previous = null;
            for (int i = 0; i < path.finalPath().size(); i++) {
                Boards.Point point = path.finalPath().get(i);
                Square square = new Square.FinalPath(xOffset + point.x() * scale, yOffset + point.y() * scale, game,
                    i + 1);
                square.setPrevious(previous);
                if (previous != null) {
                    previous.setNext(square);
                }
                if (i == 0) {
                    firstFromFinal = square;
                }
                previous = square;
            }
            if (previous == null || firstFromFinal == null) {
                throw new IllegalArgumentException("Empty final path for " + team);
            }
            previous.setNext(centre);

            for (int i = 0; i < path.commonPath().size(); i++) {
                Boards.Point point = path.commonPath().get(i);
                double x = xOffset + point.x() * scale;
                double y = yOffset + point.y() * scale;
                Square square;
                if (i == 0) {
                    square = new Square.FinalPathStart(x, y, game, team, firstFromFinal);
                    firstFromFinal.setPrevious(square);
                } else if (i == 1) {
                    square = new Square.Start(x, y, game, team);
                } else {
                    square = new Square(x, y, game);
                }
                if (previousCommon == null) {
                    loopBack = square;
                } else {
                    previousCommon.setNext(square);
                    square.setPrevious(previousCommon);
                }
                if (i == 1) {
                    startSquares.put(team, square);
                }
                if (t == teams.length - 1 && i == path.commonPath().size() - 1) {
                    square.setNext(loopBack);
                }
                previousCommon = square;
            }

            List<double[]> spawns = new ArrayList<>();
            for (int i = 0; i < board.pawns(); i++) {
                Boards.Point point = path.spawnPoints().get(i);
                spawns.add(new double[] {xOffset + point.x() * scale - cell / 2, yOffset + point.y() * scale - cell / 2});
            }
            spawnPoints.put(team, spawns);
        }
        if (loopBack != null) {
            loopBack.setPrevious(previousCommon);
        }
    }

    /** The team's start square (the second of its part of the loop). */
    public Square startSquare(Team team) {
        return startSquares.get(team);
    }

    /** Top left corners of the pawns of {@code team} off the track. */
    public List<double[]> spawnPoints(Team team) {
        return spawnPoints.get(team);
    }

    /** The centre, which wins. */
    public Square centre() {
        return centre;
    }
}
