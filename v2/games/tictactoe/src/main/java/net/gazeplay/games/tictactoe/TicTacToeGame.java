package net.gazeplay.games.tictactoe;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.tictactoe.logic.TicTacToeBoard;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.ProgressButton;

import java.time.Duration;

/**
 * Tic-tac-toe (v1 {@code ticTacToe.TicTacToe}): a 3 x 3 grid of gauge buttons. Crosses play first; noughts are
 * played by a second player or by the computer. A line of crosses (or of noughts against a second player) ends the
 * round with the win transition; a line of noughts of the computer, or a full grid, clears the grid 2 s later.
 * Gameplay identical to v1.
 */
@GazePlayGame(id = "tictactoe", legacyName = "TicTacToe", category = {GameCategory.LOGIC_MATHS, GameCategory.SELECTION},
    variants = TicTacToeVariant.class)
public final class TicTacToeGame implements Game<TicTacToeVariant> {

    static final String CELL_STYLE = "tictactoe-cell";

    /** v1 {@code onGameStarted(2000)}: the game area ignores the mouse for 2 s (not the eye tracker). */
    private static final Duration START_DELAY = Duration.ofSeconds(2);
    private static final Duration COMPUTER_DELAY = Duration.ofSeconds(1);
    private static final Duration RESTART_DELAY = Duration.ofSeconds(2);
    /** v1 {@code playWinTransition(500, ...)}. */
    private static final Duration WIN_DELAY = Duration.ofMillis(500);

    private GameContext context;
    private TicTacToeVariant variant;
    private final TicTacToeBoard board = new TicTacToeBoard();
    private final ProgressButton[][] buttons = new ProgressButton[3][3];
    private final ImageView[][] pictures = new ImageView[3][3];
    private Image white;
    private Image cross;
    private Image nought;
    private boolean crossesToPlay = true;

    @Override
    public void start(GameContext gameContext, TicTacToeVariant ticTacToeVariant) {
        this.context = gameContext;
        this.variant = ticTacToeVariant;
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();

        // v1 background(): white, and a red grid in a centred square of the height's side.
        Rectangle back = new Rectangle(0, 0, width, height);
        back.setFill(Color.WHITE);
        context.root().getChildren().add(back);
        double size = 0.05 * height;
        double margin = (width - height) / 2;
        double zone = (height - 4 * size) / 3;
        Rectangle[] walls = {
            new Rectangle(margin + size, zone + size, height - 2 * size, size),
            new Rectangle(margin + size, 2 * zone + 2 * size, height - 2 * size, size),
            new Rectangle(margin + zone + size, size, size, height - 2 * size),
            new Rectangle(margin + 2 * zone + 2 * size, size, size, height - 2 * size),
        };
        for (Rectangle wall : walls) {
            wall.setFill(Color.RED);
            context.root().getChildren().add(wall);
        }

        white = context.assets().image("images/white.png");
        cross = context.assets().image("images/crosse.png");
        nought = context.assets().image("images/nought.png");
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                ImageView picture = new ImageView(white);
                picture.setFitWidth(zone);
                picture.setFitHeight(zone);
                pictures[row][column] = picture;
                ProgressButton button = new ProgressButton(context, picture);
                StackPane node = button.node();
                node.setLayoutX(margin + (column + 1) * size + column * zone);
                node.setLayoutY((row + 1) * size + row * zone);
                button.disc().setRadius(zone / 2);
                node.getStyleClass().add(CELL_STYLE);
                node.setId(CELL_STYLE + "-" + row + "-" + column);
                int r = row;
                int c = column;
                // v1 ProgressButton.assignIndicatorUpdatable: 300 ms, then the fixation length.
                button.arm(() -> chosen(r, c));
                buttons[row][column] = button;
                context.root().getChildren().add(node);
            }
        }

        context.root().setDisable(true);
        context.scope().after(START_DELAY, () -> context.root().setDisable(false));
    }

    /** A cell is chosen by the gaze: a cross or a nought, depending on whose turn it is (v1 button action). */
    private void chosen(int row, int column) {
        setEnabled(row, column, false);
        if (crossesToPlay) {
            board.set(row, column, TicTacToeBoard.CROSS);
            pictures[row][column].setImage(cross);
            crossesToPlay = false;
            TicTacToeBoard.Outcome outcome = board.outcome();
            boolean goesOn = test(outcome);
            // v1 also let the computer play after a full grid, and then looped forever looking for an empty cell
            // (the application froze): the computer plays first in the next grid instead.
            if (goesOn && variant == TicTacToeVariant.VS_COMPUTER && outcome != TicTacToeBoard.Outcome.FULL) {
                computerTurn();
            }
        } else {
            board.set(row, column, TicTacToeBoard.NOUGHT);
            pictures[row][column].setImage(nought);
            crossesToPlay = true;
            test(board.outcome());
        }
    }

    /** v1 {@code testgame}: returns false when the round is won. */
    private boolean test(TicTacToeBoard.Outcome outcome) {
        return switch (outcome) {
            case CROSSES_WIN -> {
                win();
                yield false;
            }
            case NOUGHTS_WIN -> {
                if (variant == TicTacToeVariant.TWO_PLAYERS) {
                    win();
                    yield false;
                }
                restart();
                yield true;
            }
            case FULL -> {
                restart();
                yield true;
            }
            case ONGOING -> true;
        };
    }

    /** v1 {@code robot}: every cell waits, the computer plays 1 s later, then the empty cells come back. */
    private void computerTurn() {
        setAllEnabled(false);
        context.scope().after(COMPUTER_DELAY, () -> {
            int[] move = board.computerMove(context.random());
            if (move != null) {
                board.set(move[0], move[1], TicTacToeBoard.NOUGHT);
                pictures[move[0]][move[1]].setImage(nought);
            }
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
                    if (board.cell(row, column) == 0) {
                        setEnabled(row, column, true);
                    }
                }
            }
            test(board.outcome());
            crossesToPlay = true;
        });
    }

    /** v1 {@code restart}: the grid is frozen, then emptied 2 s later. */
    private void restart() {
        setAllEnabled(false);
        context.scope().after(RESTART_DELAY, () -> {
            board.clear();
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
                    pictures[row][column].setImage(white);
                    setEnabled(row, column, true);
                }
            }
            if (!crossesToPlay && variant == TicTacToeVariant.VS_COMPUTER) {
                computerTurn();
            }
        });
    }

    /** v1 {@code win}: the win transition, then the round's statistics. The cells stay as they are, as in v1. */
    private void win() {
        context.celebrate(WIN_DELAY, context::endRound);
    }

    private void setAllEnabled(boolean enabled) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                setEnabled(row, column, enabled);
            }
        }
    }

    /** v1 {@code active()} / {@code disable()} followed by {@code setOpacity(1)}: only the gaze changes. */
    private void setEnabled(int row, int column, boolean enabled) {
        ProgressButton button = buttons[row][column];
        button.node().setDisable(!enabled);
        button.gauge().setOpacity(0);
    }
}
