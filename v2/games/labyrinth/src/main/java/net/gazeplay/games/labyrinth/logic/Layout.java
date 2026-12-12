package net.gazeplay.games.labyrinth.logic;

import net.gazeplay.games.labyrinth.logic.Maze.Cell;

/**
 * Geometry of v1 {@code Labyrinth}, {@code GameBox}, {@code Cheese}, {@code Mouse} and the arrows of
 * {@code MouseTransparentArrows}, {@code MouseArrowsV2} and {@code MouseArrowsV3}, from the size of the game area.
 * The v1 quirks are kept: the left and right arrows swap width and height, and the gauges of some arrows are
 * offset until the first move.
 *
 * @param width  width of the game area
 * @param height height of the game area
 */
public record Layout(double width, double height) {

    /** A rectangle. */
    public record Box(double x, double y, double width, double height) {
    }

    /** Where the movement arrows are (v1 classes). */
    public enum ArrowPlacement {
        /** v1 {@code MouseTransparentArrows}: invisible arrows covering the four neighbouring cells. */
        DESTINATION,
        /** v1 {@code MouseArrowsV2}: small arrows around the mouse, which follow it. */
        AROUND_MOUSE,
        /** v1 {@code MouseArrowsV3}: large arrows on the four sides of the labyrinth, fixed. */
        AROUND_LABYRINTH
    }

    /** v1 {@code entiereRecX}. */
    public double mazeX() {
        return width * 0.25;
    }

    /** v1 {@code entiereRecY}. */
    public double mazeY() {
        return height * 0.15;
    }

    /** v1 {@code entiereRecWidth}. */
    public double mazeWidth() {
        return width * 0.6;
    }

    /** v1 {@code entiereRecHeight}. */
    public double mazeHeight() {
        return height * 0.7;
    }

    /** v1 {@code caseWidth}. */
    public double cellWidth() {
        return mazeWidth() / Maze.COLUMNS;
    }

    /** v1 {@code caseHeight}. */
    public double cellHeight() {
        return mazeHeight() / Maze.ROWS;
    }

    /** v1 {@code positionX(j)}. */
    public double x(int column) {
        return mazeX() + column * cellWidth();
    }

    /** v1 {@code positionY(i)}. */
    public double y(int row) {
        return mazeY() + row * cellHeight();
    }

    /** A cell of the labyrinth. */
    public Box cell(Cell cell) {
        return new Box(x(cell.column()), y(cell.row()), cellWidth(), cellHeight());
    }

    /** v1 {@code GameBox} gauge (never shown): position and minimum size (square). */
    public Box cellGauge(Cell cell) {
        return new Box(x(cell.column()) + cellWidth() * 0.05, y(cell.row()) + cellHeight() * 0.2, cellWidth() * 0.9,
            cellWidth() * 0.9);
    }

    /** The mouse (or character) in {@code cell}: the cell's width, 80 % of its height, at its top. */
    public Box mouse(Cell cell) {
        return new Box(x(cell.column()), y(cell.row()), cellWidth(), cellHeight() * 0.8);
    }

    /**
     * Gauge of the mouse in the "select" variants (v1 {@code MouseV4}): offset at the start, at the corner of the
     * mouse's cell after a move.
     */
    public Box mouseGauge(Cell cell, boolean moved) {
        Box mouse = mouse(cell);
        return moved ? mouse
            : new Box(mouse.x() + mouse.width() * 0.05, mouse.y() + mouse.height() * 0.2, mouse.width(), mouse.height());
    }

    /** The cheese (or house): a seventh of the game area, shifted left and down from its cell. */
    public Box cheese(Cell cell) {
        return new Box(x(cell.column()) - cellWidth() / 6, y(cell.row()) + cellHeight() / 6, width / 7, height / 7);
    }

    /** An arrow, for the mouse in {@code mouse}. */
    public Box arrow(ArrowPlacement placement, Direction direction, Cell mouse) {
        double buttonWidth = arrowWidth(placement);
        double buttonHeight = arrowHeight(placement);
        double ax;
        double ay;
        switch (placement) {
            case DESTINATION -> {
                ax = x(mouse.column()) + direction.columnStep() * cellWidth();
                ay = y(mouse.row()) + direction.rowStep() * cellHeight();
            }
            case AROUND_MOUSE -> {
                double x = x(mouse.column()) + cellWidth() / 6;
                double y = y(mouse.row()) + cellHeight() / 6;
                switch (direction) {
                    case UP -> {
                        ax = x;
                        ay = y - 1.2 * cellHeight();
                    }
                    case DOWN -> {
                        ax = x;
                        ay = y + cellHeight() * 0.8;
                    }
                    case LEFT -> {
                        ax = x - 1.25 * cellWidth();
                        ay = y;
                    }
                    case RIGHT -> {
                        ax = x + cellWidth() * 0.8;
                        ay = y;
                    }
                    default -> throw new IllegalArgumentException(direction.toString());
                }
            }
            case AROUND_LABYRINTH -> {
                double delta = height / 15;
                switch (direction) {
                    case UP -> {
                        ax = mazeX() + mazeWidth() / 2 - delta;
                        ay = mazeY() - 2 * delta;
                    }
                    case DOWN -> {
                        ax = mazeX() + mazeWidth() / 2 - delta;
                        ay = mazeY() + mazeHeight();
                    }
                    case LEFT -> {
                        ax = mazeX() - 2.5 * delta;
                        ay = mazeY() + mazeHeight() / 2 - delta;
                    }
                    case RIGHT -> {
                        ax = mazeX() + mazeWidth() + 0.5 * delta;
                        ay = mazeY() + mazeHeight() / 2 - delta;
                    }
                    default -> throw new IllegalArgumentException(direction.toString());
                }
            }
            default -> throw new IllegalArgumentException(placement.toString());
        }
        boolean horizontal = direction == Direction.LEFT || direction == Direction.RIGHT;
        // v1: the left and right arrows are created with width and height swapped.
        return horizontal ? new Box(ax, ay, buttonHeight, buttonWidth) : new Box(ax, ay, buttonWidth, buttonHeight);
    }

    /**
     * Gauge of an arrow: position and minimum size ({@code buttonDimWidth} x {@code buttonDimHeight} for every
     * arrow). v1 offset it by 5 % / 20 % of that size when created, except for the invisible arrows; arrows around
     * the mouse put it at their corner once moved.
     */
    public Box arrowGauge(ArrowPlacement placement, Direction direction, Cell mouse, boolean moved) {
        Box arrow = arrow(placement, direction, mouse);
        double gaugeWidth = arrowWidth(placement);
        double gaugeHeight = arrowHeight(placement);
        boolean offset = placement == ArrowPlacement.AROUND_LABYRINTH
            || (placement == ArrowPlacement.AROUND_MOUSE && !moved);
        return offset
            ? new Box(arrow.x() + gaugeWidth * 0.05, arrow.y() + gaugeHeight * 0.2, gaugeWidth, gaugeHeight)
            : new Box(arrow.x(), arrow.y(), gaugeWidth, gaugeHeight);
    }

    /** v1 {@code buttonDimWidth}. */
    private double arrowWidth(ArrowPlacement placement) {
        return switch (placement) {
            case DESTINATION -> cellWidth();
            case AROUND_MOUSE -> width / Maze.COLUMNS / 2.5;
            case AROUND_LABYRINTH -> width / Maze.COLUMNS;
        };
    }

    /** v1 {@code buttonDimHeight}. */
    private double arrowHeight(ArrowPlacement placement) {
        return switch (placement) {
            case DESTINATION -> cellHeight();
            case AROUND_MOUSE -> height / Maze.ROWS / 1.5;
            case AROUND_LABYRINTH -> height / Maze.ROWS;
        };
    }
}
