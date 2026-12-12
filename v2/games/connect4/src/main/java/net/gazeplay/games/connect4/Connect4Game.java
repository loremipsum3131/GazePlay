package net.gazeplay.games.connect4;

import javafx.animation.Animation;
import javafx.animation.TranslateTransition;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.util.Duration;
import net.gazeplay.games.connect4.logic.Connect4Grid;
import net.gazeplay.games.connect4.logic.Connect4Layout;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

import java.util.ArrayList;
import java.util.List;

/**
 * Connect 4 (v1 {@code connect4.Connect4}) against the computer, which plays a random column one second after the
 * player. The player chooses a column by looking at the green box above it. Four tokens in a line win; the win
 * transition is followed by a new game started by the player. Gameplay identical to v1.
 */
@GazePlayGame(id = "connect4", legacyName = "Connect4",
    category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS, GameCategory.ACTION_REACTION},
    variants = Connect4Variant.class)
public final class Connect4Game implements Game<Connect4Variant> {

    static final String COLUMN_STYLE = "connect4-column";
    static final String GAUGE_STYLE = "connect4-gauge";
    static final String CELL_STYLE = "connect4-cell";
    static final String TOKEN_STYLE = "connect4-falling-token";
    static final String CURRENT_PLAYER_STYLE = "connect4-current-player";

    private static final Color PLAYER_COLOR = Color.RED;
    private static final Color COMPUTER_COLOR = Color.YELLOW;
    private static final Color GRID_COLOR = Color.BLUE;
    private static final java.time.Duration COMPUTER_DELAY = java.time.Duration.ofSeconds(1);
    /** v1 {@code playWinTransition(50, ...)}. */
    private static final java.time.Duration WIN_DELAY = java.time.Duration.ofMillis(50);
    private static final String FALL_SOUND = "sounds/tokenFalling.mp3";

    private GameContext context;
    private final Connect4Grid grid = new Connect4Grid();
    private Connect4Layout layout;
    private int currentPlayer;
    private final Rectangle gridRectangle = new Rectangle();
    private final Pane centerPane = new Pane();
    private final Circle[][] cells = new Circle[Connect4Grid.COLUMNS][Connect4Grid.ROWS];
    private final Rectangle[] columns = new Rectangle[Connect4Grid.COLUMNS];
    private final ProgressIndicator[] gauges = new ProgressIndicator[Connect4Grid.COLUMNS];
    private final Circle currentPlayerCircle = new Circle();
    /** Falling animations, reused: as many as tokens falling at the same time (usually one). */
    private final List<TranslateTransition> falls = new ArrayList<>();

    @Override
    public void start(GameContext gameContext, Connect4Variant variant) {
        this.context = gameContext;
        currentPlayer = variant == Connect4Variant.PLAYER_START ? Connect4Grid.PLAYER : Connect4Grid.COMPUTER;
        layout = new Connect4Layout(context.widthProperty().get(), context.heightProperty().get());
        double cellSize = layout.cellSize();

        BorderPane mainPane = new BorderPane();
        context.root().getChildren().add(mainPane);

        VBox rightPane = new VBox();
        mainPane.setRight(rightPane);
        rightPane.setAlignment(Pos.CENTER);
        Label currentPlayerLabel = new Label(context.translations().text("current.player"));
        currentPlayerLabel.setTextFill(Color.WHITE);
        currentPlayerLabel.setFont(new Font(25));
        currentPlayerLabel.setPadding(new Insets(0, 40, 0, 40));
        rightPane.getChildren().add(currentPlayerLabel);
        currentPlayerCircle.setRadius(cellSize * 0.5);
        // v1: red at first whoever starts; then the colour of the player to play.
        currentPlayerCircle.setFill(PLAYER_COLOR);
        currentPlayerCircle.getStyleClass().add(CURRENT_PLAYER_STYLE);
        rightPane.getChildren().add(currentPlayerCircle);

        mainPane.setCenter(centerPane);
        gridRectangle.setFill(GRID_COLOR);
        centerPane.getChildren().add(gridRectangle);
        for (int column = 0; column < Connect4Grid.COLUMNS; column++) {
            for (int row = 0; row < Connect4Grid.ROWS; row++) {
                Circle cell = new Circle();
                cell.getStyleClass().add(CELL_STYLE);
                cell.setId(CELL_STYLE + "-" + column + "-" + row);
                cells[column][row] = cell;
                centerPane.getChildren().add(cell);
            }
        }

        Pane topPane = new Pane();
        mainPane.setTop(topPane);
        DwellSpec dwellSpec = DwellSpec.of(context.settings().fixationLength());
        for (int index = 0; index < Connect4Grid.COLUMNS; index++) {
            int column = index;
            Rectangle box = new Rectangle();
            box.setFill(column % 2 == 0 ? Color.GREEN : Color.LIME);
            box.getStyleClass().add(COLUMN_STYLE);
            box.setId(COLUMN_STYLE + "-" + column);
            columns[column] = box;
            ProgressIndicator gauge = new ProgressIndicator(0);
            gauge.setMouseTransparent(true);
            gauge.setStyle(context.settings().progressBarStyle());
            gauge.getStyleClass().add(GAUGE_STYLE);
            gauges[column] = gauge;
            topPane.getChildren().addAll(box, gauge);

            // v1: a Timeline of FIXATION_LENGTH started at the entry (no start delay) when the player may play
            // that column, stopped at the exit. The box is disabled otherwise: as in v1, an entry while it may not
            // be played is ignored until the gaze leaves and comes back.
            DwellRegistration dwell = context.gaze().onDwell(box, dwellSpec, () -> putToken(column));
            gauge.progressProperty().bind(dwell.progressProperty());
            gauge.opacityProperty().bind(Bindings.when(dwell.progressProperty().greaterThan(0)
                .and(dwell.progressProperty().lessThan(1))).then(1.0).otherwise(0.0));
        }

        place();
        refreshCells();
        refreshColumns();
        // v1: the board follows the size of the window.
        context.scope().listen(context.widthProperty(), (observable, before, after) -> resized());
        context.scope().listen(context.heightProperty(), (observable, before, after) -> resized());

        if (currentPlayer == Connect4Grid.COMPUTER) {
            computerPlay();
        }
    }

    private void resized() {
        layout = new Connect4Layout(context.widthProperty().get(), context.heightProperty().get());
        place();
        refreshCells();
    }

    /** v1 {@code resize} (the current player's disc keeps its first size, as in v1). */
    private void place() {
        double cellSize = layout.cellSize();
        gridRectangle.setX(layout.gridX());
        gridRectangle.setY(0);
        gridRectangle.setWidth(layout.gridWidth());
        gridRectangle.setHeight(layout.gridHeight());
        for (int column = 0; column < Connect4Grid.COLUMNS; column++) {
            for (int row = 0; row < Connect4Grid.ROWS; row++) {
                Circle cell = cells[column][row];
                cell.setCenterX(layout.gridX() + (column + 0.5) * cellSize);
                cell.setCenterY((row + 0.5) * cellSize);
                cell.setRadius(cellSize * 0.4);
            }
            Rectangle box = columns[column];
            box.setX(layout.gridX() + column * cellSize);
            box.setY(0);
            box.setWidth(cellSize);
            box.setHeight(layout.gridY());
            // v1: the gauge is a square as large as possible, centred on the box.
            double side = Math.min(layout.gridY(), cellSize);
            ProgressIndicator gauge = gauges[column];
            gauge.setTranslateX(layout.gridX() + cellSize * column + (cellSize - side) / 2);
            gauge.setTranslateY((layout.gridY() - side) / 2);
            gauge.setMinSize(side, side);
        }
    }

    /** v1 {@code drawTokens}. */
    private void refreshCells() {
        for (int column = 0; column < Connect4Grid.COLUMNS; column++) {
            for (int row = 0; row < Connect4Grid.ROWS; row++) {
                cells[column][row].setFill(switch (grid.cell(column, row)) {
                    case Connect4Grid.PLAYER -> PLAYER_COLOR;
                    case Connect4Grid.COMPUTER -> COMPUTER_COLOR;
                    default -> Color.WHITE;
                });
            }
        }
    }

    /** A column can be chosen while it is the player's turn and it is not full (v1 test at the entry). */
    private void refreshColumns() {
        List<Integer> plays = grid.possiblePlays();
        for (int column = 0; column < Connect4Grid.COLUMNS; column++) {
            columns[column].setDisable(currentPlayer != Connect4Grid.PLAYER || !plays.contains(column));
        }
    }

    private void setCurrentPlayer(int player) {
        if (player != currentPlayer) {
            currentPlayer = player;
            currentPlayerCircle.setFill(player == Connect4Grid.PLAYER ? PLAYER_COLOR : COMPUTER_COLOR);
        }
        refreshColumns();
    }

    /** v1 {@code putToken}. */
    private void putToken(int column) {
        int row = grid.drop(column, currentPlayer);
        if (row >= 0) {
            double cellSize = layout.cellSize();
            Circle token = new Circle(layout.gridX() + (column + 0.5) * cellSize, 0.5 * cellSize, cellSize * 0.4);
            token.setFill(currentPlayer == Connect4Grid.PLAYER ? PLAYER_COLOR : COMPUTER_COLOR);
            token.getStyleClass().add(TOKEN_STYLE);
            centerPane.getChildren().add(token);
            TranslateTransition fall = idleFall();
            fall.setNode(token);
            fall.setDuration(Duration.millis(Connect4Layout.fallMillis(row)));
            fall.setByY(row * cellSize);
            fall.setOnFinished(event -> {
                // v1 redrew every cell over the token; the token is no longer needed.
                centerPane.getChildren().remove(token);
                refreshCells();
                context.audio().play(FALL_SOUND);
            });
            fall.playFromStart();
        }
        if (grid.winner() != 0) {
            // v1: the player to play does not change; the player may still play during the transition if they won.
            refreshColumns();
            context.celebrate(WIN_DELAY, this::restart);
        } else {
            setCurrentPlayer(currentPlayer % 2 + 1);
            if (currentPlayer == Connect4Grid.COMPUTER) {
                context.scope().after(COMPUTER_DELAY, this::computerPlay);
            }
        }
    }

    /** v1 {@code playIA}; with a full grid (a draw), v1 failed here and the game stayed still: nothing happens. */
    private void computerPlay() {
        int column = grid.computerPlay(context.random());
        if (column >= 0) {
            putToken(column);
        }
    }

    /** v1 {@code restart}: an empty grid, and the player plays first whatever the variant. */
    private void restart() {
        grid.clear();
        refreshCells();
        setCurrentPlayer(Connect4Grid.PLAYER);
    }

    private TranslateTransition idleFall() {
        for (TranslateTransition fall : falls) {
            if (fall.getStatus() != Animation.Status.RUNNING) {
                return fall;
            }
        }
        TranslateTransition fall = context.scope().animate(new TranslateTransition());
        falls.add(fall);
        return fall;
    }
}
