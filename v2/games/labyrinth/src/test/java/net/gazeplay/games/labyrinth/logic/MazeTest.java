package net.gazeplay.games.labyrinth.logic;

import net.gazeplay.games.labyrinth.logic.Maze.Cell;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MazeTest {

    @Test
    void theFourCornersAreAlwaysDugAndEveryFreeCellIsReachable() {
        for (long seed = 0; seed < 500; seed++) {
            Maze maze = Maze.generate(new Random(seed));
            assertThat(maze.isFree(0, 0)).isTrue();
            assertThat(maze.isFree(Maze.ROWS - 1, 0)).as("seed %d", seed).isTrue();
            assertThat(maze.isFree(0, Maze.COLUMNS - 1)).as("seed %d", seed).isTrue();
            assertThat(maze.isFree(Maze.ROWS - 1, Maze.COLUMNS - 1)).as("seed %d", seed).isTrue();
            assertThat(reachable(maze)).as("seed %d", seed).isEqualTo(freeCells(maze));
        }
    }

    @Test
    void theDigOrderListsEveryFreeCellButTheFirstOnce() {
        for (long seed = 0; seed < 200; seed++) {
            Maze maze = Maze.generate(new Random(seed));
            Set<Cell> free = freeCells(maze);
            free.remove(new Cell(0, 0));
            assertThat(maze.digOrder()).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(free);
        }
    }

    @Test
    void theRobotDigsAPathOfNeighbours() {
        // Each dug cell touches a cell dug before it (or the start), so the animation digs connected corridors.
        for (long seed = 0; seed < 200; seed++) {
            Maze maze = Maze.generate(new Random(seed));
            Set<Cell> dug = new HashSet<>();
            dug.add(new Cell(0, 0));
            for (Cell cell : maze.digOrder()) {
                assertThat(dug.stream().anyMatch(other -> Math.abs(other.row() - cell.row())
                    + Math.abs(other.column() - cell.column()) == 1)).as("seed %d, %s", seed, cell).isTrue();
                dug.add(cell);
            }
        }
    }

    @Test
    void mazesVary() {
        Set<String> layouts = new HashSet<>();
        for (long seed = 0; seed < 50; seed++) {
            layouts.add(freeCells(Maze.generate(new Random(seed))).toString());
        }
        assertThat(layouts).hasSizeGreaterThan(10);
    }

    @Test
    void sameSeedSameMaze() {
        assertThat(Maze.generate(new Random(7)).digOrder()).isEqualTo(Maze.generate(new Random(7)).digOrder());
    }

    @Test
    void outsideTheGridIsNotFree() {
        Maze maze = Maze.generate(new Random(1));
        assertThat(maze.isFree(-1, 0)).isFalse();
        assertThat(maze.isFree(0, -1)).isFalse();
        assertThat(maze.isFree(Maze.ROWS, 0)).isFalse();
        assertThat(maze.isFree(0, Maze.COLUMNS)).isFalse();
    }

    @Test
    void ofChecksItsSize() {
        assertThatThrownBy(() -> Maze.of(new boolean[3][6])).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Maze.of(new boolean[4][5])).isInstanceOf(IllegalArgumentException.class);
    }

    static Set<Cell> freeCells(Maze maze) {
        Set<Cell> free = new HashSet<>();
        for (int row = 0; row < Maze.ROWS; row++) {
            for (int column = 0; column < Maze.COLUMNS; column++) {
                if (maze.isFree(row, column)) {
                    free.add(new Cell(row, column));
                }
            }
        }
        return free;
    }

    private static Set<Cell> reachable(Maze maze) {
        Set<Cell> seen = new HashSet<>();
        Deque<Cell> queue = new ArrayDeque<>();
        queue.add(new Cell(0, 0));
        seen.add(new Cell(0, 0));
        while (!queue.isEmpty()) {
            Cell cell = queue.poll();
            for (Direction direction : Direction.values()) {
                Cell next = new Cell(cell.row() + direction.rowStep(), cell.column() + direction.columnStep());
                if (maze.isFree(next.row(), next.column()) && seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return seen;
    }
}
