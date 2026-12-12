package net.gazeplay.games.goosegame.logic;

import java.util.Set;

/** The 64 squares of v1 {@code GooseGame}, placed on the board drawn at ({@code xOffset}, {@code yOffset}). */
public final class GooseTrack {

    /** v1 squares of the geese: the pawn moves again by its throw. */
    private static final Set<Integer> REPEAT = Set.of(5, 9, 13, 18, 24, 28, 34, 36, 40, 45, 49, 54);

    private final Square first;

    public GooseTrack(double xOffset, double yOffset, double scale, Square.Game game) {
        Square previous = null;
        Square start = null;
        Square.Bridge bridge = null;
        for (int i = 0; i < BoardPositions.count(); i++) {
            double[] point = BoardPositions.square(i);
            double x = xOffset + point[0] * scale;
            double y = yOffset + point[1] * scale;
            Square square;
            if (REPEAT.contains(i)) {
                square = new Square.Repeat(i, x, y, previous, game);
            } else if (i == 31 || i == 52) {
                square = new Square.Prison(i, x, y, previous, game, i == 31 ? "message.well" : "message.prison");
            } else if (i == 19) {
                square = new Square.Skip(i, x, y, previous, game, 2);
            } else if (i == 58) {
                square = new Square.Restart(i, x, y, previous, game, start);
            } else if (i == 7) {
                bridge = new Square.Bridge(i, x, y, previous, game);
                square = bridge;
            } else if (i == 63) {
                square = new Square.End(i, x, y, previous, game);
            } else {
                square = new Square(i, x, y, previous, game);
            }
            if (i == 32 && bridge != null) {
                bridge.setDestination(square);
            }
            if (previous != null) {
                previous.setNext(square);
            } else {
                start = square;
            }
            previous = square;
        }
        first = start;
    }

    /** Square 0, where the pawns start. */
    public Square first() {
        return first;
    }
}
