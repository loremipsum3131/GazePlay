package net.gazeplay.games.labyrinth.logic;

import net.gazeplay.games.labyrinth.logic.Layout.ArrowPlacement;
import net.gazeplay.games.labyrinth.logic.Layout.Box;
import net.gazeplay.games.labyrinth.logic.Maze.Cell;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** v1 values for a 1200 x 900 game area (cells of 120 x 157.5). */
class LayoutTest {

    private static final Layout LAYOUT = new Layout(1200, 900);
    private static final Cell CELL = new Cell(1, 2);

    @Test
    void labyrinthAndCells() {
        assertThat(LAYOUT.mazeX()).isEqualTo(300);
        assertThat(LAYOUT.mazeY()).isEqualTo(135);
        assertThat(LAYOUT.mazeWidth()).isEqualTo(720);
        assertThat(LAYOUT.mazeHeight()).isCloseTo(630, within(1e-9));
        assertBox(LAYOUT.cell(CELL), 540, 292.5, 120, 157.5);
        assertBox(LAYOUT.cellGauge(CELL), 546, 324, 108, 108);
        assertBox(LAYOUT.mouse(CELL), 540, 292.5, 120, 126);
        assertBox(LAYOUT.mouseGauge(CELL, false), 546, 317.7, 120, 126);
        assertBox(LAYOUT.mouseGauge(CELL, true), 540, 292.5, 120, 126);
        assertBox(LAYOUT.cheese(CELL), 520, 318.75, 1200 / 7.0, 900 / 7.0);
    }

    @Test
    void destinationArrowsCoverTheNeighboursWithLeftAndRightSwapped() {
        assertBox(LAYOUT.arrow(ArrowPlacement.DESTINATION, Direction.UP, CELL), 540, 135, 120, 157.5);
        assertBox(LAYOUT.arrow(ArrowPlacement.DESTINATION, Direction.DOWN, CELL), 540, 450, 120, 157.5);
        assertBox(LAYOUT.arrow(ArrowPlacement.DESTINATION, Direction.LEFT, CELL), 420, 292.5, 157.5, 120);
        assertBox(LAYOUT.arrow(ArrowPlacement.DESTINATION, Direction.RIGHT, CELL), 660, 292.5, 157.5, 120);
        assertBox(LAYOUT.arrowGauge(ArrowPlacement.DESTINATION, Direction.LEFT, CELL, false), 420, 292.5, 120, 157.5);
    }

    @Test
    void arrowsAroundTheMouse() {
        // x = 540 + 20, y = 292.5 + 26.25; buttons 80 x 150.
        assertBox(LAYOUT.arrow(ArrowPlacement.AROUND_MOUSE, Direction.UP, CELL), 560, 318.75 - 189, 80, 150);
        assertBox(LAYOUT.arrow(ArrowPlacement.AROUND_MOUSE, Direction.DOWN, CELL), 560, 318.75 + 126, 80, 150);
        assertBox(LAYOUT.arrow(ArrowPlacement.AROUND_MOUSE, Direction.LEFT, CELL), 410, 318.75, 150, 80);
        assertBox(LAYOUT.arrow(ArrowPlacement.AROUND_MOUSE, Direction.RIGHT, CELL), 656, 318.75, 150, 80);
        assertBox(LAYOUT.arrowGauge(ArrowPlacement.AROUND_MOUSE, Direction.RIGHT, CELL, false), 660, 348.75, 80, 150);
        assertBox(LAYOUT.arrowGauge(ArrowPlacement.AROUND_MOUSE, Direction.RIGHT, CELL, true), 656, 318.75, 80, 150);
    }

    @Test
    void arrowsAroundTheLabyrinthDoNotDependOnTheMouse() {
        // delta = 60; buttons 200 x 225.
        for (Cell cell : new Cell[] {new Cell(0, 0), CELL}) {
            assertBox(LAYOUT.arrow(ArrowPlacement.AROUND_LABYRINTH, Direction.UP, cell), 600, 15, 200, 225);
            assertBox(LAYOUT.arrow(ArrowPlacement.AROUND_LABYRINTH, Direction.DOWN, cell), 600, 765, 200, 225);
            assertBox(LAYOUT.arrow(ArrowPlacement.AROUND_LABYRINTH, Direction.LEFT, cell), 150, 390, 225, 200);
            assertBox(LAYOUT.arrow(ArrowPlacement.AROUND_LABYRINTH, Direction.RIGHT, cell), 1050, 390, 225, 200);
            assertBox(LAYOUT.arrowGauge(ArrowPlacement.AROUND_LABYRINTH, Direction.UP, cell, true), 610, 60, 200,
                225);
        }
    }

    private static void assertBox(Box box, double x, double y, double width, double height) {
        assertThat(box.x()).as("x of %s", box).isCloseTo(x, within(1e-6));
        assertThat(box.y()).as("y of %s", box).isCloseTo(y, within(1e-6));
        assertThat(box.width()).as("width of %s", box).isCloseTo(width, within(1e-6));
        assertThat(box.height()).as("height of %s", box).isCloseTo(height, within(1e-6));
    }
}
