package net.gazeplay.games.slidingpuzzle;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import net.gazeplay.games.slidingpuzzle.logic.PuzzleBoard;
import net.gazeplay.games.slidingpuzzle.logic.PuzzleLayout;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.GazeRegistration;

import java.util.ArrayList;
import java.util.List;

/**
 * Sliding puzzle (v1 {@code slidingpuzzle.SlidingPuzzle}): eight tiles and the empty square in a 3 x 3 grid;
 * looking at a tile next to the empty square slides it there. Once the picture is back together, the win transition
 * plays and a new puzzle is dealt. Gameplay identical to v1.
 */
@GazePlayGame(id = "slidingpuzzle", legacyName = "Puzzle",
    category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS, GameCategory.MEMORIZATION},
    variants = PuzzleVariant.class)
public final class SlidingPuzzleGame implements Game<PuzzleVariant> {

    static final String TILE_STYLE = "slidingpuzzle-tile";
    static final String GAUGE_STYLE = "slidingpuzzle-gauge";

    /** v1 {@code onGameStarted(2000)}: the game area ignores the mouse for 2 s (not the eye tracker). */
    private static final java.time.Duration START_DELAY = java.time.Duration.ofSeconds(2);
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(500);
    private static final Duration TILE_MOVE = Duration.millis(100);
    private static final Duration EMPTY_MOVE = Duration.millis(200);
    /** v1 opacity of a gauge while a tile is looked at. */
    private static final double GAUGE_OPACITY = 0.7;

    private GameContext context;
    private PuzzleVariant variant;
    private PuzzleLayout layout;
    private PuzzleBoard board;
    private final Rectangle[] tiles = new Rectangle[PuzzleBoard.EMPTY];
    private final ProgressIndicator[] gauges = new ProgressIndicator[PuzzleBoard.EMPTY];
    private final Group[] nodes = new Group[PuzzleBoard.EMPTY];
    /** One move animation per tile, reused by every puzzle (v1 {@code currentTimeline}). */
    private final Timeline[] moves = new Timeline[PuzzleBoard.EMPTY];
    private final List<GazeRegistration> registrations = new ArrayList<>();

    @Override
    public void start(GameContext gameContext, PuzzleVariant puzzleVariant) {
        this.context = gameContext;
        this.variant = puzzleVariant;
        layout = new PuzzleLayout(context.widthProperty().get(), context.heightProperty().get());
        Rectangle background = new Rectangle(0, 0, layout.width(), layout.height());
        background.widthProperty().bind(context.widthProperty());
        background.heightProperty().bind(context.heightProperty());
        background.setFill(Color.rgb(50, 50, 50));
        context.root().getChildren().add(background);
        for (int tile = 1; tile <= PuzzleBoard.EMPTY; tile++) {
            Timeline move = context.scope().animate(new Timeline());
            int moved = tile;
            move.setOnFinished(event -> moveFinished(moved));
            moves[tile - 1] = move;
        }
        deal();
    }

    /** v1 {@code launch}: a new puzzle, new tiles; the mouse is ignored for 2 s. */
    private void deal() {
        registrations.forEach(GazeRegistration::close);
        registrations.clear();
        for (int tile = 1; tile <= PuzzleBoard.EMPTY; tile++) {
            moves[tile - 1].stop();
            if (nodes[tile - 1] != null) {
                context.root().getChildren().remove(nodes[tile - 1]);
            }
        }
        board = PuzzleBoard.deal(context.random());
        int size = layout.tileSize();
        for (int tile = 1; tile <= PuzzleBoard.EMPTY; tile++) {
            int cell = board.cell(tile);
            Rectangle rectangle = new Rectangle(layout.x(cell), layout.y(cell), size, size);
            rectangle.setFill(new ImagePattern(context.assets().image(variant.picture(tile)), 0, 0, 1, 1, true));
            rectangle.getStyleClass().add(TILE_STYLE);
            rectangle.setId(TILE_STYLE + "-" + tile);
            ProgressIndicator gauge = new ProgressIndicator(0);
            gauge.setTranslateX(layout.x(cell));
            gauge.setTranslateY(layout.y(cell));
            gauge.setMinSize(size, size);
            gauge.setOpacity(0);
            gauge.setMouseTransparent(true);
            gauge.getStyleClass().add(GAUGE_STYLE);
            tiles[tile - 1] = rectangle;
            gauges[tile - 1] = gauge;
            nodes[tile - 1] = new Group(rectangle, gauge);
            context.root().getChildren().add(nodes[tile - 1]);
            if (tile != PuzzleBoard.EMPTY) {
                arm(tile);
            }
        }
        refreshTiles();
        context.root().setDisable(true);
        context.scope().after(START_DELAY, () -> context.root().setDisable(false));
    }

    /**
     * v1: a Timeline of FIXATION_LENGTH started at the entry (no start delay) if the tile is next to the empty
     * square and not moving; the gauge (0.7 opacity) shows from the entry to the exit, full once the tile moved.
     */
    private void arm(int tile) {
        Rectangle rectangle = tiles[tile - 1];
        ProgressIndicator gauge = gauges[tile - 1];
        DwellRegistration dwell = context.gaze().onDwell(rectangle, DwellSpec.of(context.settings().fixationLength()),
            () -> slide(tile));
        gauge.progressProperty().bind(dwell.progressProperty());
        GazeRegistration visits = context.gaze().onGaze(rectangle, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                gauge.setStyle(context.settings().progressBarStyle());
                gauge.setOpacity(GAUGE_OPACITY);
            } else if (type == GazeEventType.EXITED) {
                gauge.setOpacity(0);
            }
        });
        registrations.add(dwell);
        registrations.add(visits);
    }

    /** Only the tiles next to the empty square, and not moving, react to the gaze (v1 test at the entry). */
    private void refreshTiles() {
        for (int tile = 1; tile < PuzzleBoard.EMPTY; tile++) {
            boolean moving = moves[tile - 1].getStatus() == Animation.Status.RUNNING;
            tiles[tile - 1].setDisable(moving || !board.canMove(tile));
        }
    }

    /** v1: the tile and the empty square swap places, in 100 ms and 200 ms. */
    private void slide(int tile) {
        int from = board.cell(tile);
        int to = board.cell(PuzzleBoard.EMPTY);
        ProgressIndicator gauge = gauges[tile - 1];
        gauge.setTranslateX(layout.x(to));
        gauge.setTranslateY(layout.y(to));
        gauges[PuzzleBoard.EMPTY - 1].setOpacity(0);
        animate(PuzzleBoard.EMPTY, from, EMPTY_MOVE);
        animate(tile, to, TILE_MOVE);
        board.move(tile);
        refreshTiles();
        if (board.solved()) {
            context.stats().goalReached();
            gauge.setOpacity(0);
        }
    }

    private void animate(int tile, int cell, Duration duration) {
        Timeline move = moves[tile - 1];
        move.stop();
        Rectangle rectangle = tiles[tile - 1];
        move.getKeyFrames().setAll(new KeyFrame(duration,
            new KeyValue(rectangle.xProperty(), layout.x(cell)), new KeyValue(rectangle.yProperty(), layout.y(cell))));
        move.playFromStart();
    }

    private void moveFinished(int tile) {
        refreshTiles();
        // v1: the win transition starts when the last tile has slid into place, then a new puzzle.
        if (tile != PuzzleBoard.EMPTY && board.solved()) {
            context.celebrate(WIN_DELAY, this::deal);
        }
    }
}
