package net.gazeplay.games.blocs;

import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.blocs.logic.BlocGrid;
import net.gazeplay.games.blocs.logic.BlocsRules;
import net.gazeplay.games.blocs.logic.PictureLayout;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.UserImages;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * v1 {@code blocs.Blocs}, shared by Blocks and ScratchCard: a picture is hidden under a grid of blocks; the gaze
 * removes them (one by one, or in a disc with the trail); once the share of {@link BlocsRules#percentsForWin()}
 * is cleared, the whole picture shows, the win transition plays and a new picture starts.
 */
final class BlocsBoard {

    /** v1 picture folder ({@code Utils.getImagesSubdirectory("blocs")}), default images when empty. */
    private static final String PICTURES = "blocs";

    private final BlocsRules rules;
    private final BlocGrid grid;
    private final Rectangle picture = new Rectangle();
    private final Group blocks = new Group();
    private final Rectangle[][] blockNodes;
    /** Receives the gaze over the whole game area; the blocks themselves are drawn only. */
    private final Rectangle gazeArea = new Rectangle();
    private GameContext context;
    private UserImages pictures;
    private double cellWidth;
    private double cellHeight;

    BlocsBoard(BlocsRules rules) {
        this.rules = rules;
        this.grid = new BlocGrid(rules);
        this.blockNodes = new Rectangle[rules.columns()][rules.lines()];
    }

    void start(GameContext gameContext) {
        this.context = gameContext;
        this.pictures = context.userImages(PICTURES);
        picture.getStyleClass().add("blocs-picture");
        blocks.getStyleClass().add("blocs-blocks");
        blocks.setMouseTransparent(true);
        for (int i = 0; i < rules.columns(); i++) {
            for (int j = 0; j < rules.lines(); j++) {
                Rectangle block = new Rectangle();
                block.setMouseTransparent(true);
                blockNodes[i][j] = block;
                // v1 order: column by column, each block brought to the front, so later blocks cover earlier ones.
                blocks.getChildren().add(block);
            }
        }
        gazeArea.getStyleClass().add("blocs-area");
        gazeArea.setFill(Color.TRANSPARENT);
        context.root().getChildren().addAll(picture, blocks, gazeArea);

        // v1: each block reacts as soon as the gaze or the mouse enters it (no fixation). One target over the
        // whole area finds the block under the gaze as JavaFX picked it in v1 (BlocGrid.cellAt).
        context.gaze().onGaze(gazeArea, (type, x, y) -> {
            if (type != GazeEventType.EXITED) {
                lookAt(x, y);
            }
        });
        newRound();
    }

    /** v1 {@code launch()}: a new picture under a full grid, laid out for the current size of the game area. */
    private void newRound() {
        // v1 onGameStarted(2000), after each new picture: the game area is disabled for 2 s. JavaFX does not
        // pick inside a disabled subtree, so only the mouse is held back; the eye tracker reads each node's own
        // flag and is never blocked (same as v1).
        context.root().setDisable(true);
        context.scope().after(java.time.Duration.ofSeconds(2), () -> context.root().setDisable(false));
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        grid.reset();
        cellWidth = width / rules.columns();
        cellHeight = height / rules.lines();

        // v1 layout: full height, natural ratio, centred (a wide picture overflows on both sides). Decoded at the
        // area's height; the width bound only stops extreme panoramas from being decoded huge. Drawn before the
        // block colours, as in v1 (same random sequence).
        Image image = pictures.randomFitting(4 * width, height);
        PictureLayout layout = PictureLayout.of(image.getWidth(), image.getHeight(), width, height);
        picture.setX(layout.x());
        picture.setY(layout.y());
        picture.setWidth(layout.width());
        picture.setHeight(layout.height());
        picture.setFill(new ImagePattern(image));

        // v1 ignores BACKGROUND_ENABLED here: white blocks on a light background, black on a dark one.
        Color cover = context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? Color.WHITE : Color.BLACK;
        RandomGenerator random = context.random();
        for (int i = 0; i < rules.columns(); i++) {
            for (int j = 0; j < rules.lines(); j++) {
                Rectangle block = blockNodes[i][j];
                // width + 1, height + 1: no seam between the blocks (v1).
                block.setX(i * cellWidth);
                block.setY(j * cellHeight);
                block.setWidth(cellWidth + 1);
                block.setHeight(cellHeight + 1);
                block.setFill(rules.colors()
                    ? new Color(random.nextDouble(), random.nextDouble(), random.nextDouble(), 1)
                    : cover);
                block.setVisible(true);
            }
        }
        gazeArea.setWidth(width);
        gazeArea.setHeight(height);
    }

    private void lookAt(double x, double y) {
        grid.cellAt(x, y, cellWidth, cellHeight).ifPresent(cell -> {
            hide(grid.look(cell.column(), cell.line()));
            if (grid.checkWin()) {
                hide(grid.clearAll());
                // v1 updateScore: only the goal count of the limiter is ported.
                context.stats().goalReached();
                // v1 playWinTransition(0, clear + launch): a new picture after the transition.
                context.celebrate(this::newRound);
            }
        });
    }

    private void hide(List<BlocGrid.Cell> cells) {
        for (BlocGrid.Cell cell : cells) {
            blockNodes[cell.column()][cell.line()].setVisible(false);
        }
    }
}
