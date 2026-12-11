package net.gazeplay.games.rushhour.logic;

import java.util.List;

/**
 * Rules of v1 {@code RushHour}, without JavaFX: a 6 x 6 garage surrounded by a wall one cell thick, with a door
 * in the right wall on row 2 (v1 {@code door}), cars moving one cell at a time along their axis.
 *
 * <p>v1 tested the shapes of the nodes against each other ({@code Shape.intersect}); on whole cells this is:
 * <ul>
 *   <li>a car may not overlap another car;</li>
 *   <li>a car may not overlap the wall, unless it overlaps the door cell (v1 then skipped the wall test);</li>
 *   <li>the game is won when the taxi no longer overlaps the ground (the garage and its wall), that is when it has
 *       gone through the door (v1 {@code toWinListener}).</li>
 * </ul>
 * Beyond the wall there is nothing: a car out of the garage may go on moving away.
 */
public final class Garage {

    /** Columns inside the wall (v1 {@code garageWidth}). */
    public static final int WIDTH = 6;
    /** Rows inside the wall (v1 {@code garageHeight}). */
    public static final int HEIGHT = 6;
    /** Column of the door: in the right wall (v1 x = {@code garageWidth + 1} in cells of the ground). */
    public static final int DOOR_COLUMN = WIDTH;
    /** Row of the door (v1 y = {@code garageHeight / 2} in cells of the ground, whose row 0 is the wall). */
    public static final int DOOR_ROW = HEIGHT / 2 - 1;

    /**
     * Result of an attempted move.
     *
     * @param moved     whether the car moved (otherwise it hit a car or the wall and stayed in place)
     * @param taxiFreed whether the attempted position puts the taxi out of the garage. v1 checked it before the
     *                  collisions, on the attempted position
     */
    public record Move(boolean moved, boolean taxiFreed) {
    }

    private final List<CarSpec> cars;
    private final int[] columns;
    private final int[] rows;

    public Garage(Level level) {
        this.cars = level.cars();
        this.columns = new int[cars.size()];
        this.rows = new int[cars.size()];
        for (int car = 0; car < cars.size(); car++) {
            columns[car] = cars.get(car).x();
            rows[car] = cars.get(car).y();
        }
    }

    public int carCount() {
        return cars.size();
    }

    public CarSpec spec(int car) {
        return cars.get(car);
    }

    /** Current column of the left of {@code car}. */
    public int column(int car) {
        return columns[car];
    }

    /** Current row of the top of {@code car}. */
    public int row(int car) {
        return rows[car];
    }

    /**
     * Moves {@code car} one cell along its axis (v1 {@code Car.moveTo}): {@code way} is -1 (left or up) or +1
     * (right or down). A move into a car or the wall is undone.
     */
    public Move move(int car, int way) {
        if (way != -1 && way != 1) {
            throw new IllegalArgumentException("way must be -1 or 1: " + way);
        }
        CarSpec spec = cars.get(car);
        int column = columns[car] + (spec.horizontal() ? way : 0);
        int row = rows[car] + (spec.horizontal() ? 0 : way);
        boolean taxiFreed = car == Level.TAXI && !onGround(column, row, spec);
        if (blocked(car, column, row)) {
            return new Move(false, taxiFreed);
        }
        columns[car] = column;
        rows[car] = row;
        return new Move(true, taxiFreed);
    }

    /** Whether {@code car} at ({@code column}, {@code row}) would overlap another car or the wall. */
    public boolean blocked(int car, int column, int row) {
        CarSpec spec = cars.get(car);
        for (int other = 0; other < cars.size(); other++) {
            if (other != car && overlap(column, row, spec, columns[other], rows[other], cars.get(other))) {
                return true;
            }
        }
        return !coversDoor(column, row, spec) && touchesWall(column, row, spec);
    }

    /** Whether the taxi is out of the garage. */
    public boolean taxiFreed() {
        return !onGround(columns[Level.TAXI], rows[Level.TAXI], cars.get(Level.TAXI));
    }

    private static boolean overlap(int column, int row, CarSpec spec, int otherColumn, int otherRow, CarSpec other) {
        return column < otherColumn + other.width() && otherColumn < column + spec.width()
            && row < otherRow + other.height() && otherRow < row + spec.height();
    }

    private static boolean coversDoor(int column, int row, CarSpec spec) {
        return column <= DOOR_COLUMN && DOOR_COLUMN < column + spec.width()
            && row <= DOOR_ROW && DOOR_ROW < row + spec.height();
    }

    /** Whether a cell of the car is a cell of the wall (the ring around the garage, door included). */
    private static boolean touchesWall(int column, int row, CarSpec spec) {
        for (int x = column; x < column + spec.width(); x++) {
            for (int y = row; y < row + spec.height(); y++) {
                boolean onGround = x >= -1 && x <= WIDTH && y >= -1 && y <= HEIGHT;
                boolean inside = x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
                if (onGround && !inside) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether the car overlaps the ground: the garage and its wall (v1 {@code ground}). */
    private static boolean onGround(int column, int row, CarSpec spec) {
        return column < WIDTH + 1 && -1 < column + spec.width() && row < HEIGHT + 1 && -1 < row + spec.height();
    }
}
