package net.gazeplay.games.labyrinth;

import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.labyrinth.logic.Direction;
import net.gazeplay.games.labyrinth.logic.Layout;
import net.gazeplay.games.labyrinth.logic.Maze;
import net.gazeplay.games.labyrinth.logic.Maze.Cell;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Settings;
import net.gazeplay.sdk.testkit.FxToolkit;
import net.gazeplay.sdk.testkit.GameHarness;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plays the labyrinth for real with a simulated gaze, for every variant, then checks that nothing leaks. The maze is
 * read from the scene (the walls), then the mouse is led by the arrows or, selected, by looking at the cells.
 */
@Tag("fx")
class LabyrinthGameSmokeTest {

    private static final Settings FAST = new Settings(Duration.ofMillis(400), 1, 0, 0, true, BackgroundStyle.DARK, 100,
        Locale.ENGLISH);
    private static final Duration FIXATION = Duration.ofMillis(700);
    private static final Duration GLANCE = Duration.ofMillis(150);

    @ParameterizedTest
    @EnumSource(LabyrinthVariant.class)
    void theMouseMovesByGazeAndNotIntoAWall(LabyrinthVariant variant) {
        try (GameHarness harness = GameHarness.launch(LabyrinthGame.class, variant, FAST)) {
            waitForMouse(harness);
            boolean[][] walls = walls(harness);
            int dug = 0;
            for (boolean[] row : walls) {
                for (boolean wall : row) {
                    dug += wall ? 0 : 1;
                }
            }
            // Animated variants: every dug cell is a new cell over the wall it replaces, as in v1.
            assertThat(cellNodes(harness)).isEqualTo(Maze.ROWS * Maze.COLUMNS + (variant.animated() ? dug - 1 : 0));
            assertThat(mouseCell(harness)).isEqualTo(new Cell(0, 0));
            assertThat(cheeseCell(harness)).isNotEqualTo(new Cell(0, 0));
            Cell cheese = cheeseCell(harness);
            assertThat(walls[cheese.row()][cheese.column()]).isFalse();

            if (variant.usesArrows()) {
                // Up is never possible from the top left cell: no gauge, no move.
                harness.fixate(node -> (LabyrinthBoard.ARROW_ID + Direction.UP).equals(node.getId()), FIXATION);
                harness.lookAway();
                assertThat(mouseCell(harness)).isEqualTo(new Cell(0, 0));
            } else {
                // Not selected yet: looking at a neighbour does nothing.
                Direction first = walls[0][1] ? Direction.DOWN : Direction.RIGHT;
                lookAtCell(harness, step(new Cell(0, 0), first), FIXATION);
                harness.lookAway();
                assertThat(mouseCell(harness)).isEqualTo(new Cell(0, 0));
                harness.fixate(node -> LabyrinthBoard.MOUSE_ID.equals(node.getId()), FIXATION);
            }

            Direction first = walls[0][1] ? Direction.DOWN : Direction.RIGHT;
            Cell target = step(new Cell(0, 0), first);
            move(harness, variant, first);
            assertThat(mouseCell(harness)).isEqualTo(target);
            assertThat(harness.goalsReached()).isEqualTo(target.equals(cheese) ? 1 : 0);
        }
    }

    @ParameterizedTest
    @EnumSource(value = LabyrinthVariant.class, names = {"LOOK_DESTINATION", "OTHER_LOOK_LOCAL_ARROWS",
        "LOOK_GLOBAL_ARROWS", "SELECT_THEN_LOOK_DESTINATION"})
    void reachingTheCheeseScoresAndMovesIt(LabyrinthVariant variant) {
        try (GameHarness harness = GameHarness.launch(LabyrinthGame.class, variant, FAST)) {
            waitForMouse(harness);
            boolean[][] walls = walls(harness);
            Cell cheese = cheeseCell(harness);
            List<Direction> path = path(walls, new Cell(0, 0), cheese);
            if (!variant.usesArrows()) {
                harness.fixate(node -> LabyrinthBoard.MOUSE_ID.equals(node.getId()), FIXATION);
            }
            Cell expected = new Cell(0, 0);
            for (Direction direction : path) {
                assertThat(harness.goalsReached()).isZero();
                move(harness, variant, direction);
                expected = step(expected, direction);
                assertThat(mouseCell(harness)).isEqualTo(expected);
            }
            assertThat(harness.goalsReached()).isEqualTo(1);
            assertThat(cheeseCell(harness)).isNotEqualTo(cheese).isNotEqualTo(expected);
        }
    }

    @Test
    void aCellFarFromTheSelectedMouseDeselectsIt() {
        try (GameHarness harness = GameHarness.launch(LabyrinthGame.class,
            LabyrinthVariant.OTHER_SELECT_THEN_LOOK_DESTINATION, FAST)) {
            waitForMouse(harness);
            boolean[][] walls = walls(harness);
            harness.fixate(node -> LabyrinthBoard.MOUSE_ID.equals(node.getId()), FIXATION);
            lookAtCell(harness, new Cell(Maze.ROWS - 1, Maze.COLUMNS - 1), GLANCE);
            Direction first = walls[0][1] ? Direction.DOWN : Direction.RIGHT;
            lookAtCell(harness, step(new Cell(0, 0), first), GLANCE);
            harness.lookAway();
            assertThat(mouseCell(harness)).isEqualTo(new Cell(0, 0));

            // Selected again, it follows the gaze.
            harness.fixate(node -> LabyrinthBoard.MOUSE_ID.equals(node.getId()), FIXATION);
            lookAtCell(harness, step(new Cell(0, 0), first), GLANCE);
            assertThat(mouseCell(harness)).isEqualTo(step(new Cell(0, 0), first));
        }
    }

    @Test
    void theGaugeShowsOnlyOnAnArrowThatCanBeUsed() {
        try (GameHarness harness = GameHarness.launch(LabyrinthGame.class, LabyrinthVariant.LOOK_LOCAL_ARROWS, FAST)) {
            waitForMouse(harness);
            boolean[][] walls = walls(harness);
            Direction possible = walls[0][1] ? Direction.DOWN : Direction.RIGHT;
            assertThat(opacity(harness, LabyrinthBoard.ARROW_ID + Direction.UP))
                .isEqualTo(LabyrinthBoard.LIGHT_OPACITY);
            assertThat(opacity(harness, LabyrinthBoard.ARROW_ID + possible)).isEqualTo(1);

            harness.fixate(node -> (LabyrinthBoard.ARROW_ID + Direction.UP).equals(node.getId()), GLANCE);
            assertThat(opacity(harness, LabyrinthBoard.ARROW_GAUGE_ID + Direction.UP)).isZero();
            harness.fixate(node -> (LabyrinthBoard.ARROW_ID + possible).equals(node.getId()), GLANCE);
            assertThat(opacity(harness, LabyrinthBoard.ARROW_GAUGE_ID + possible)).isEqualTo(1);
            harness.lookAway();
            assertThat(opacity(harness, LabyrinthBoard.ARROW_GAUGE_ID + possible)).isZero();
            assertThat(mouseCell(harness)).isEqualTo(new Cell(0, 0));
        }
    }

    /** One move: a fixation on the arrow, or (mouse selected) a look at the neighbouring cell. */
    private static void move(GameHarness harness, LabyrinthVariant variant, Direction direction) {
        if (variant.usesArrows()) {
            harness.fixate(node -> (LabyrinthBoard.ARROW_ID + direction).equals(node.getId()), FIXATION);
            harness.lookAway();
        } else {
            Cell next = step(mouseCell(harness), direction);
            lookAtCell(harness, next, GLANCE);
        }
    }

    private static void lookAtCell(GameHarness harness, Cell cell, Duration duration) {
        String id = LabyrinthBoard.CELL_STYLE + "-" + cell.row() + "-" + cell.column();
        harness.fixate(node -> id.equals(node.getId()), duration);
    }

    private static Cell step(Cell cell, Direction direction) {
        return new Cell(cell.row() + direction.rowStep(), cell.column() + direction.columnStep());
    }

    private static List<Direction> path(boolean[][] walls, Cell from, Cell to) {
        Map<Cell, Direction> cameBy = new HashMap<>();
        Deque<Cell> queue = new ArrayDeque<>(List.of(from));
        cameBy.put(from, Direction.UP);
        while (!queue.isEmpty() && !cameBy.containsKey(to)) {
            Cell cell = queue.poll();
            for (Direction direction : Direction.values()) {
                Cell next = step(cell, direction);
                if (next.row() >= 0 && next.row() < Maze.ROWS && next.column() >= 0 && next.column() < Maze.COLUMNS
                    && !walls[next.row()][next.column()] && !cameBy.containsKey(next)) {
                    cameBy.put(next, direction);
                    queue.add(next);
                }
            }
        }
        assertThat(cameBy).as("the cheese is reachable").containsKey(to);
        List<Direction> path = new ArrayList<>();
        for (Cell cell = to; !cell.equals(from); ) {
            Direction direction = cameBy.get(cell);
            path.addFirst(direction);
            cell = new Cell(cell.row() - direction.rowStep(), cell.column() - direction.columnStep());
        }
        return path;
    }

    private static void waitForMouse(GameHarness harness) {
        harness.waitUntil(() -> FxToolkit.call(() -> harness.context().root()
            .lookup("#" + LabyrinthBoard.MOUSE_ID) != null), Duration.ofSeconds(5), "the mouse");
    }

    // Separate methods: no reference to the game's nodes stays on the test's stack while close() checks leaks.

    /** The walls, from the topmost node of each cell. */
    private static boolean[][] walls(GameHarness harness) {
        return FxToolkit.call(() -> {
            boolean[][] walls = new boolean[Maze.ROWS][Maze.COLUMNS];
            for (Node node : harness.context().root().getChildren()) {
                if (node.getStyleClass().contains(LabyrinthBoard.CELL_STYLE)) {
                    String id = node.getId();
                    int row = Character.digit(id.charAt(id.length() - 3), 10);
                    int column = Character.digit(id.charAt(id.length() - 1), 10);
                    walls[row][column] = node.getStyleClass().contains(LabyrinthBoard.WALL_STYLE);
                }
            }
            return walls;
        });
    }

    private static int cellNodes(GameHarness harness) {
        return FxToolkit.call(() -> (int) harness.context().root().getChildren().stream()
            .filter(node -> node.getStyleClass().contains(LabyrinthBoard.CELL_STYLE)).count());
    }

    private static Cell mouseCell(GameHarness harness) {
        return FxToolkit.call(() -> {
            Layout layout = layout(harness);
            Rectangle mouse = (Rectangle) harness.context().root().lookup("#" + LabyrinthBoard.MOUSE_ID);
            return new Cell((int) Math.round((mouse.getY() - layout.mazeY()) / layout.cellHeight()),
                (int) Math.round((mouse.getX() - layout.mazeX()) / layout.cellWidth()));
        });
    }

    private static Cell cheeseCell(GameHarness harness) {
        return FxToolkit.call(() -> {
            Layout layout = layout(harness);
            Rectangle cheese = (Rectangle) harness.context().root().lookup("#" + LabyrinthBoard.CHEESE_ID);
            return new Cell(
                (int) Math.round((cheese.getY() - layout.cellHeight() / 6 - layout.mazeY()) / layout.cellHeight()),
                (int) Math.round((cheese.getX() + layout.cellWidth() / 6 - layout.mazeX()) / layout.cellWidth()));
        });
    }

    private static double opacity(GameHarness harness, String id) {
        return FxToolkit.call(() -> harness.context().root().lookup("#" + id).getOpacity());
    }

    private static Layout layout(GameHarness harness) {
        return new Layout(harness.context().widthProperty().get(), harness.context().heightProperty().get());
    }
}
