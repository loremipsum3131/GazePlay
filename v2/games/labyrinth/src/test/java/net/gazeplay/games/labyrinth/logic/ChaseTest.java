package net.gazeplay.games.labyrinth.logic;

import net.gazeplay.games.labyrinth.logic.Chase.Orientation;
import net.gazeplay.games.labyrinth.logic.Maze.Cell;
import net.gazeplay.games.labyrinth.logic.SelectThenLook.Outcome;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChaseTest {

    private static final boolean O = false;
    private static final boolean X = true;

    /** A corridor along the top row and down the last column, and a free cell at the bottom left. */
    private static final boolean[][] CORRIDOR = {
        {O, O, O, O, O, O},
        {O, X, X, X, X, O},
        {O, X, X, X, X, O},
        {O, X, X, X, X, O},
    };

    @Test
    void theMouseStartsTopLeftFacingFront() {
        Chase chase = new Chase(Maze.of(CORRIDOR), new Random(0));
        assertThat(chase.mouse()).isEqualTo(new Cell(0, 0));
        assertThat(chase.orientation()).isEqualTo(Orientation.FRONT);
        assertThat(chase.canMove(Direction.UP)).isFalse();
        assertThat(chase.canMove(Direction.LEFT)).isFalse();
        assertThat(chase.canMove(Direction.RIGHT)).isTrue();
        assertThat(chase.canMove(Direction.DOWN)).isTrue();
    }

    @Test
    void movesTurnTheMouse() {
        Chase chase = new Chase(Maze.of(CORRIDOR), new Random(0));
        chase.move(Direction.RIGHT);
        assertThat(chase.orientation()).isEqualTo(Orientation.RIGHT);
        chase.move(Direction.LEFT);
        assertThat(chase.orientation()).isEqualTo(Orientation.LEFT);
        chase.move(Direction.DOWN);
        assertThat(chase.orientation()).isEqualTo(Orientation.FRONT);
        chase.move(Direction.UP);
        assertThat(chase.orientation()).isEqualTo(Orientation.BACK);
        assertThat(chase.mouse()).isEqualTo(new Cell(0, 0));
    }

    @Test
    void wallsAndDiagonalsAreRefused() {
        Chase chase = new Chase(Maze.of(CORRIDOR), new Random(0));
        assertThatThrownBy(() -> chase.move(Direction.UP)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> chase.moveTo(new Cell(1, 1))).isInstanceOf(IllegalArgumentException.class);
        chase.move(Direction.DOWN);
        assertThat(chase.canMove(Direction.RIGHT)).isFalse();
        assertThat(chase.canGoTo(new Cell(1, 1))).isFalse();
        assertThat(chase.isNextToMouse(new Cell(1, 1))).isTrue();
    }

    @Test
    void theCheeseIsNeverOnAWallNorOnTheMouse() {
        Random random = new Random(3);
        for (int i = 0; i < 300; i++) {
            Chase chase = new Chase(Maze.of(CORRIDOR), random);
            Cell cheese = chase.placeCheese();
            assertThat(CORRIDOR[cheese.row()][cheese.column()]).isFalse();
            assertThat(cheese).isNotEqualTo(new Cell(0, 0));
        }
    }

    @Test
    void reachingTheCheeseMovesItElsewhere() {
        Chase chase = new Chase(Maze.of(CORRIDOR), new Random(5));
        Cell cheese = chase.placeCheese();
        int moves = 0;
        while (!chase.mouse().equals(cheese)) {
            Direction next = towards(chase.mouse(), cheese);
            boolean reached = chase.move(next);
            moves++;
            assertThat(reached).isEqualTo(chase.mouse().equals(cheese));
            if (reached) {
                assertThat(chase.cheese()).isNotEqualTo(cheese).isNotEqualTo(chase.mouse());
                return;
            }
            assertThat(moves).isLessThan(20);
        }
    }

    @Test
    void selectThenLookMovesOnlyWhenSelectedAndDeselectsFarAway() {
        Chase chase = new Chase(Maze.of(CORRIDOR), new Random(0));
        chase.placeCheese();
        SelectThenLook selection = new SelectThenLook(chase);

        assertThat(selection.canSelect()).isTrue();
        assertThat(selection.entered(new Cell(0, 1))).isEqualTo(Outcome.NONE);
        assertThat(chase.mouse()).isEqualTo(new Cell(0, 0));

        selection.select();
        assertThat(selection.canSelect()).isFalse();
        assertThat(selection.ignores(new Cell(0, 0))).isTrue();
        assertThat(selection.entered(new Cell(0, 0))).isEqualTo(Outcome.NONE);
        assertThat(selection.entered(new Cell(1, 0))).isIn(Outcome.MOVED, Outcome.REACHED_CHEESE);
        assertThat(chase.mouse()).isEqualTo(new Cell(1, 0));
        assertThat(selection.ignores(new Cell(1, 0))).isTrue();

        // A neighbouring wall: nothing, still selected.
        assertThat(selection.entered(new Cell(1, 1))).isEqualTo(Outcome.NONE);
        assertThat(selection.isSelected()).isTrue();

        // A cell that is not next to the mouse: deselected, then nothing moves.
        assertThat(selection.entered(new Cell(3, 5))).isEqualTo(Outcome.DESELECTED);
        assertThat(selection.isSelected()).isFalse();
        assertThat(selection.entered(new Cell(2, 0))).isEqualTo(Outcome.NONE);
        assertThat(chase.mouse()).isEqualTo(new Cell(1, 0));
    }

    @Test
    void selectThenLookReportsTheCheese() {
        Chase chase = new Chase(Maze.of(CORRIDOR), new Random(0));
        Cell cheese;
        do {
            cheese = chase.placeCheese();
        } while (!cheese.equals(new Cell(0, 1)));
        SelectThenLook selection = new SelectThenLook(chase);
        selection.select();
        assertThat(selection.entered(new Cell(0, 1))).isEqualTo(Outcome.REACHED_CHEESE);
        assertThat(chase.cheese()).isNotEqualTo(new Cell(0, 1));
    }

    @Test
    void charactersAreTheSeventeenV1Animals() {
        assertThat(Characters.ALL).hasSize(17).doesNotHaveDuplicates().doesNotContain("lapin");
        Random random = new Random(1);
        java.util.Set<String> drawn = new java.util.HashSet<>();
        for (int i = 0; i < 500; i++) {
            drawn.add(Characters.draw(random));
        }
        assertThat(drawn).containsExactlyInAnyOrderElementsOf(Characters.ALL);
    }

    private static Direction towards(Cell from, Cell to) {
        // In the corridor: along the top row, then down the last column, or down the first one.
        if (to.column() == 0) {
            return Direction.DOWN;
        }
        if (from.row() == 0 && from.column() < to.column()) {
            return Direction.RIGHT;
        }
        return Direction.DOWN;
    }
}
