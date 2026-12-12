package net.gazeplay.games.labyrinth.logic;

import net.gazeplay.games.labyrinth.logic.Maze.Cell;

import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * The mouse (or character) and the cheese (or house) in the labyrinth (v1 {@code Mouse}, {@code Cheese},
 * {@code Labyrinth.testIfCheese}): moves, orientation of the mouse, cheese reached and moved elsewhere.
 */
public final class Chase {

    /** Which way the mouse looks (v1 {@code orientation}: its picture). */
    public enum Orientation {
        /** v1 {@code "front"} ({@code mouseFront.png}), the start and after a move down. */
        FRONT,
        /** v1 {@code "back"}, after a move up. */
        BACK,
        /** v1 {@code "left"}. */
        LEFT,
        /** v1 {@code "right"}. */
        RIGHT
    }

    private final Maze maze;
    private final RandomGenerator random;
    private Cell mouse = new Cell(0, 0);
    private Cell cheese;
    private Orientation orientation = Orientation.FRONT;

    /** The mouse in the top left cell; the cheese is placed by {@link #placeCheese()}. */
    public Chase(Maze maze, RandomGenerator random) {
        this.maze = Objects.requireNonNull(maze, "maze");
        this.random = Objects.requireNonNull(random, "random");
    }

    /** Cell of the mouse. */
    public Cell mouse() {
        return mouse;
    }

    /** Cell of the cheese ({@code null} before {@link #placeCheese()}). */
    public Cell cheese() {
        return cheese;
    }

    /** Which way the mouse looks. */
    public Orientation orientation() {
        return orientation;
    }

    /**
     * v1 {@code moveCheese}: random cells (row, then column) until a free one that is not the mouse's.
     *
     * @return the new cell of the cheese
     */
    public Cell placeCheese() {
        int row;
        int column;
        do {
            row = random.nextInt(Maze.ROWS);
            column = random.nextInt(Maze.COLUMNS);
        } while (maze.isWall(row, column) || mouse.equals(new Cell(row, column)));
        cheese = new Cell(row, column);
        return cheese;
    }

    /** Whether the mouse can move one cell towards {@code direction} (v1 test of each arrow). */
    public boolean canMove(Direction direction) {
        return maze.isFree(mouse.row() + direction.rowStep(), mouse.column() + direction.columnStep());
    }

    /** Whether {@code cell} is next to the mouse, not diagonally (v1 {@code GameBox.isNextTo}). */
    public boolean isNextToMouse(Cell cell) {
        int rows = Math.abs(cell.row() - mouse.row());
        int columns = Math.abs(cell.column() - mouse.column());
        return rows + columns == 1;
    }

    /** Whether the mouse can go to {@code cell} in one move. */
    public boolean canGoTo(Cell cell) {
        return isNextToMouse(cell) && maze.isFree(cell.row(), cell.column());
    }

    /**
     * Moves the mouse to a neighbouring free cell (v1 {@code reOrientateMouse}, then the move, then
     * {@code testIfCheese}). When it reaches the cheese, the cheese goes to another cell.
     *
     * @return whether the mouse reached the cheese
     * @throws IllegalArgumentException if the mouse cannot go there
     */
    public boolean moveTo(Cell cell) {
        if (!canGoTo(cell)) {
            throw new IllegalArgumentException("The mouse at " + mouse + " cannot go to " + cell);
        }
        if (cell.column() != mouse.column()) {
            orientation = cell.column() > mouse.column() ? Orientation.RIGHT : Orientation.LEFT;
        } else {
            orientation = cell.row() > mouse.row() ? Orientation.FRONT : Orientation.BACK;
        }
        mouse = cell;
        if (mouse.equals(cheese)) {
            placeCheese();
            return true;
        }
        return false;
    }

    /** {@link #moveTo} the cell towards {@code direction}. */
    public boolean move(Direction direction) {
        return moveTo(new Cell(mouse.row() + direction.rowStep(), mouse.column() + direction.columnStep()));
    }
}
