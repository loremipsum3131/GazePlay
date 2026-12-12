package net.gazeplay.games.labyrinth;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.labyrinth.logic.Characters;
import net.gazeplay.games.labyrinth.logic.Chase;
import net.gazeplay.games.labyrinth.logic.Direction;
import net.gazeplay.games.labyrinth.logic.Layout;
import net.gazeplay.games.labyrinth.logic.Layout.ArrowPlacement;
import net.gazeplay.games.labyrinth.logic.Layout.Box;
import net.gazeplay.games.labyrinth.logic.Maze;
import net.gazeplay.games.labyrinth.logic.Maze.Cell;
import net.gazeplay.games.labyrinth.logic.SelectThenLook;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The labyrinth, the mouse (or character), its controls and the cheese (or house): v1 {@code Labyrinth},
 * {@code GameBox}, {@code Cheese}, {@code MouseTransparentArrows}, {@code MouseArrowsV2}, {@code MouseArrowsV3} and
 * {@code MouseV4}, with the same nodes in the same order (the gaze areas are therefore the same). Nodes are moved,
 * not recreated, as in v1.
 */
final class LabyrinthBoard {

    /** Style class of the cells; their ids are {@code labyrinth-cell-<row>-<column>}. */
    static final String CELL_STYLE = "labyrinth-cell";
    /** Style class of the walls. */
    static final String WALL_STYLE = "labyrinth-wall";
    /** Id of the mouse (or character). */
    static final String MOUSE_ID = "labyrinth-mouse";
    /** Id of the mouse's gauge ("select" variants). */
    static final String MOUSE_GAUGE_ID = "labyrinth-mouse-gauge";
    /** Id of the cheese (or house). */
    static final String CHEESE_ID = "labyrinth-cheese";
    /** Ids of the arrows: {@code labyrinth-arrow-<DIRECTION>}. */
    static final String ARROW_ID = "labyrinth-arrow-";
    /** Ids of the arrows' gauges: {@code labyrinth-arrow-gauge-<DIRECTION>}. */
    static final String ARROW_GAUGE_ID = "labyrinth-arrow-gauge-";

    /** v1 delay between two cells dug by the animated variants. */
    static final Duration DIG_STEP = Duration.millis(20);
    /** v1 opacity of an arrow that cannot be used. */
    static final double LIGHT_OPACITY = 0.5;

    private static final Color WALL = Color.web("#501010");
    private static final List<Direction> DIRECTIONS = List.of(Direction.UP, Direction.DOWN, Direction.LEFT,
        Direction.RIGHT);

    private final GameContext context;
    private final LabyrinthVariant variant;
    private final Layout layout;
    private final Maze maze;
    private final Node[][] cells = new Node[Maze.ROWS][Maze.COLUMNS];
    /** The animated variants: one cell dug every 20 ms. */
    private final Timeline dig;
    private final Rectangle mouse = new Rectangle();
    private final Rectangle cheese = new Rectangle();
    private final Map<Direction, Rectangle> arrows = new EnumMap<>(Direction.class);
    private final Map<Direction, ProgressIndicator> arrowGauges = new EnumMap<>(Direction.class);
    /** Per arrow: the move was possible when the gaze entered it (v1 tested it at the entry only). */
    private final Map<Direction, Boolean> arrowAccepted = new EnumMap<>(Direction.class);
    private final ProgressIndicator mouseGauge = new ProgressIndicator(0);

    private Chase chase;
    private SelectThenLook selection;
    /** "Select" variants: the current fixation on the mouse may select it (v1 timeline running). */
    private boolean selecting;
    /** The mouse has moved once (v1 recomputed some gauge positions without their initial offset). */
    private boolean moved;
    private String character;
    private DwellRegistration mouseDwell;

    LabyrinthBoard(GameContext context, LabyrinthVariant variant) {
        this.context = context;
        this.variant = variant;
        this.layout = new Layout(context.widthProperty().get(), context.heightProperty().get());
        this.maze = Maze.generate(context.random());
        this.dig = context.scope().animate(new Timeline());
    }

    void start() {
        Rectangle background = new Rectangle(layout.mazeX(), layout.mazeY(), layout.mazeWidth(), layout.mazeHeight());
        context.root().getChildren().add(background);

        for (int row = 0; row < Maze.ROWS; row++) {
            for (int column = 0; column < Maze.COLUMNS; column++) {
                // Animated variants: every cell is a wall but the top left one, then the cells are dug.
                boolean wall = variant.animated() ? row != 0 || column != 0 : maze.isWall(row, column);
                addCell(new Cell(row, column), wall);
            }
        }
        List<Cell> toDig = maze.digOrder();
        if (!variant.animated() || toDig.isEmpty()) {
            startChase();
            return;
        }
        // v1 anim(20): a chain of 20 ms pauses, each digging a cell (a new free cell over the wall); the mouse and
        // the cheese appear with the last one.
        for (int index = 0; index < toDig.size(); index++) {
            Cell cell = toDig.get(index);
            boolean last = index == toDig.size() - 1;
            dig.getKeyFrames().add(new KeyFrame(DIG_STEP.multiply(index + 1.0), event -> {
                addCell(cell, false);
                if (last) {
                    startChase();
                }
            }));
        }
        dig.play();
    }

    /** v1 {@code GameBox}: the cell, and a gauge that is never shown (it widens the cell's gaze area as in v1). */
    private void addCell(Cell cell, boolean wall) {
        Box box = layout.cell(cell);
        Rectangle square = new Rectangle(box.x(), box.y(), box.width(), box.height());
        if (wall) {
            square.setFill(WALL);
        } else {
            square.setStrokeWidth(0.5);
            square.setStroke(Color.DARKORANGE);
            square.setFill(Color.BEIGE);
        }
        Box gaugeBox = layout.cellGauge(cell);
        ProgressIndicator gauge = new ProgressIndicator(0);
        gauge.setTranslateX(gaugeBox.x());
        gauge.setTranslateY(gaugeBox.y());
        gauge.setMinWidth(gaugeBox.width());
        gauge.setMinHeight(gaugeBox.height());
        gauge.setOpacity(0);
        Group group = new Group(square, gauge);
        group.getStyleClass().add(CELL_STYLE);
        if (wall) {
            group.getStyleClass().add(WALL_STYLE);
        }
        group.setId(CELL_STYLE + "-" + cell.row() + "-" + cell.column());
        cells[cell.row()][cell.column()] = group;
        context.root().getChildren().add(group);
    }

    /** v1 end of {@code launch} (or of the animation): the mouse with its controls, then the cheese. */
    private void startChase() {
        if (variant.otherCharacter()) {
            character = Characters.draw(context.random());
        }
        chase = new Chase(maze, context.random());
        mouse.setId(MOUSE_ID);
        placeMouse();
        showMouse(false);
        Group mouseGroup = new Group(mouse);
        context.root().getChildren().add(mouseGroup);
        if (variant.usesArrows()) {
            addArrows(mouseGroup, variant.arrows());
        } else {
            addSelection(mouseGroup);
        }

        chase.placeCheese();
        cheese.setId(CHEESE_ID);
        cheese.setMouseTransparent(true);
        cheese.setFill(new ImagePattern(context.assets().image(
            variant.otherCharacter() ? "images/house.png" : "images/cheese.png")));
        placeCheese();
        context.root().getChildren().add(new Group(cheese));
        context.stats().addGoalsToReach(1);
    }

    // Arrows (v1 MouseArrows and its subclasses).

    private void addArrows(Group mouseGroup, ArrowPlacement placement) {
        for (Direction direction : DIRECTIONS) {
            Rectangle arrow = new Rectangle();
            arrow.setId(ARROW_ID + direction);
            if (placement == ArrowPlacement.DESTINATION) {
                // v1 TransparentArrow.png: a fully transparent picture.
                arrow.setFill(Color.TRANSPARENT);
            }
            arrows.put(direction, arrow);
            arrowAccepted.put(direction, false);

            ProgressIndicator gauge = new ProgressIndicator(0);
            gauge.setId(ARROW_GAUGE_ID + direction);
            gauge.setMouseTransparent(true);
            gauge.setOpacity(0);
            arrowGauges.put(direction, gauge);

            // v1: a Timeline of FIXATION_LENGTH, without start delay, started at the entry if the move is possible
            // then, stopped at the exit.
            DwellRegistration dwell = context.gaze().onDwell(arrow,
                DwellSpec.of(context.settings().fixationLength()), () -> arrowFixed(direction));
            gauge.progressProperty().bind(dwell.progressProperty());
            context.gaze().onGaze(arrow, (type, x, y) -> {
                if (type == GazeEventType.ENTERED) {
                    boolean possible = chase.canMove(direction);
                    arrowAccepted.put(direction, possible);
                    if (possible) {
                        gauge.setStyle(context.settings().progressBarStyle());
                        gauge.setOpacity(1);
                    }
                } else if (type == GazeEventType.EXITED) {
                    arrowAccepted.put(direction, false);
                    gauge.setOpacity(0);
                }
            });
        }
        // v1 order: the four arrows, then their four gauges.
        for (Direction direction : DIRECTIONS) {
            mouseGroup.getChildren().add(arrows.get(direction));
        }
        for (Direction direction : DIRECTIONS) {
            mouseGroup.getChildren().add(arrowGauges.get(direction));
        }
        placeArrows();
        colourArrows();
    }

    private void arrowFixed(Direction direction) {
        if (!arrowAccepted.get(direction) || !chase.canMove(direction)) {
            return;
        }
        arrowAccepted.put(direction, false);
        arrowGauges.get(direction).setOpacity(0);
        boolean reached = chase.move(direction);
        moved = true;
        showMouse(false);
        placeMouse();
        placeArrows();
        colourArrows();
        if (reached) {
            cheeseReached();
        }
    }

    private void placeArrows() {
        ArrowPlacement placement = variant.arrows();
        for (Direction direction : DIRECTIONS) {
            Box box = layout.arrow(placement, direction, chase.mouse());
            Rectangle arrow = arrows.get(direction);
            arrow.setX(box.x());
            arrow.setY(box.y());
            arrow.setWidth(box.width());
            arrow.setHeight(box.height());
            Box gaugeBox = layout.arrowGauge(placement, direction, chase.mouse(), moved);
            ProgressIndicator gauge = arrowGauges.get(direction);
            gauge.setTranslateX(gaugeBox.x());
            gauge.setTranslateY(gaugeBox.y());
            gauge.setMinWidth(gaugeBox.width());
            gauge.setMinHeight(gaugeBox.height());
        }
    }

    /** v1 {@code updateArrowsColor} (none for the invisible arrows): bold if the move is possible, else light. */
    private void colourArrows() {
        if (variant.arrows() == ArrowPlacement.DESTINATION) {
            return;
        }
        for (Direction direction : DIRECTIONS) {
            Rectangle arrow = arrows.get(direction);
            boolean possible = chase.canMove(direction);
            String suffix = possible ? "Arrow.png" : "ArrowLight.png";
            arrow.setFill(new ImagePattern(context.assets().image("images/" + direction.imageName() + suffix)));
            arrow.setOpacity(possible ? 1 : LIGHT_OPACITY);
        }
    }

    // Select then look (v1 MouseV4).

    private void addSelection(Group mouseGroup) {
        selection = new SelectThenLook(chase);
        mouseGauge.setId(MOUSE_GAUGE_ID);
        mouseGauge.setMouseTransparent(true);
        mouseGauge.setOpacity(0);
        placeMouseGauge();
        mouseGroup.getChildren().add(mouseGauge);

        // v1: a Timeline of FIXATION_LENGTH, without start delay, started at the entry while the mouse is not
        // selected, stopped at the exit of the mouse and at the exit of any other cell.
        mouseDwell = context.gaze().onDwell(mouse, DwellSpec.of(context.settings().fixationLength()),
            this::mouseFixed);
        context.gaze().onGaze(mouse, (type, x, y) -> {
            if (type == GazeEventType.ENTERED && selection.canSelect()) {
                selecting = true;
                mouseGauge.progressProperty().bind(mouseDwell.progressProperty());
                mouseGauge.setStyle(context.settings().progressBarStyle());
                mouseGauge.setOpacity(1);
            } else if (type == GazeEventType.EXITED) {
                selecting = false;
                mouseGauge.progressProperty().unbind();
                mouseGauge.setProgress(0);
                mouseGauge.setOpacity(0);
            }
        });

        for (int row = 0; row < Maze.ROWS; row++) {
            for (int column = 0; column < Maze.COLUMNS; column++) {
                Cell cell = new Cell(row, column);
                context.gaze().onGaze(cells[row][column], (type, x, y) -> cellEvent(cell, type));
            }
        }
    }

    private void mouseFixed() {
        if (!selecting) {
            return;
        }
        selecting = false;
        selection.select();
        showMouse(true);
        mouseGauge.setOpacity(0);
    }

    private void cellEvent(Cell cell, GazeEventType type) {
        if (selection.ignores(cell)) {
            return;
        }
        if (type == GazeEventType.ENTERED) {
            switch (selection.entered(cell)) {
                case MOVED -> mouseMoved();
                case REACHED_CHEESE -> {
                    mouseMoved();
                    cheeseReached();
                }
                case DESELECTED -> showMouse(false);
                case NONE -> {
                    // A neighbouring wall, or the mouse is not selected.
                }
            }
        } else if (type == GazeEventType.EXITED && selecting) {
            // v1: leaving any other cell stopped the fixation on the mouse; its gauge stayed shown, frozen.
            selecting = false;
            mouseGauge.progressProperty().unbind();
        }
    }

    /** v1: {@code reOrientateMouse} then {@code putInBold}, the mouse and its gauge moved. */
    private void mouseMoved() {
        moved = true;
        showMouse(true);
        placeMouse();
        placeMouseGauge();
    }

    private void placeMouseGauge() {
        Box box = layout.mouseGauge(chase.mouse(), moved);
        mouseGauge.setTranslateX(box.x());
        mouseGauge.setTranslateY(box.y());
        mouseGauge.setMinWidth(box.width());
        mouseGauge.setMinHeight(box.height());
    }

    // Mouse and cheese.

    private void placeMouse() {
        Box box = layout.mouse(chase.mouse());
        mouse.setX(box.x());
        mouse.setY(box.y());
        mouse.setWidth(box.width());
        mouse.setHeight(box.height());
    }

    /** v1 {@code putInBold} / {@code putInLight}: the mouse's picture for its orientation, or the character. */
    private void showMouse(boolean bold) {
        String path;
        if (character != null) {
            path = "images/characters/" + character + ".png";
        } else {
            String name = switch (chase.orientation()) {
                case FRONT -> "mouseFront";
                case BACK -> "mouseBack";
                case LEFT -> "mouseLeft";
                case RIGHT -> "mouseRight";
            };
            path = "images/" + name + (bold ? "Bold" : "") + ".png";
        }
        Image image = context.assets().image(path);
        mouse.setFill(new ImagePattern(image));
    }

    private void placeCheese() {
        Box box = layout.cheese(chase.cheese());
        cheese.setX(box.x());
        cheese.setY(box.y());
        cheese.setWidth(box.width());
        cheese.setHeight(box.height());
    }

    /** v1 {@code testIfCheese}: a goal, the cheese elsewhere, one more goal to reach. */
    private void cheeseReached() {
        context.stats().goalReached();
        placeCheese();
        context.stats().addGoalsToReach(1);
    }
}
