package net.gazeplay.games.scratchcard;

import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.scratchcard.logic.PictureLayout;
import net.gazeplay.games.scratchcard.logic.ScratchGrid;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.UserImages;

/**
 * Scratch card (v1 {@code ScratchCard}, which ran {@code blocs.Blocs(100, 100, colors = false, 0.6f, useTrail =
 * true)}): a picture is hidden under 100 x 100 blocks of the background colour; the gaze scratches them away in a
 * disc around it; once 60 % are gone, the whole picture shows, the win transition plays and a new card starts.
 */
@GazePlayGame(id = "scratchcard", legacyName = "ScratchCard", category = GameCategory.ACTION_REACTION)
public final class ScratchCardGame implements Game<NoVariant> {

    /** v1: 100 lines, 100 columns. */
    private static final int SIZE = 100;
    /** v1 {@code percents4Win}. */
    private static final float PERCENTS_FOR_WIN = 0.6f;
    /** v1 picture folder ({@code Utils.getImagesSubdirectory("blocs")}), default images when empty. */
    private static final String PICTURES = "blocs";

    private GameContext context;
    private UserImages pictures;
    private final ScratchGrid grid = new ScratchGrid(SIZE, SIZE, PERCENTS_FOR_WIN);
    private final Rectangle picture = new Rectangle();
    private final Group blocks = new Group();
    private final Rectangle[][] blockNodes = new Rectangle[SIZE][SIZE];
    /** Receives the gaze over the whole card; the blocks themselves are drawn only. */
    private final Rectangle scratchArea = new Rectangle();
    private double cellWidth;
    private double cellHeight;

    @Override
    public void start(GameContext gameContext, NoVariant variant) {
        this.context = gameContext;
        this.pictures = context.userImages(PICTURES);
        picture.getStyleClass().add("scratchcard-picture");
        blocks.getStyleClass().add("scratchcard-blocks");
        blocks.setMouseTransparent(true);
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                Rectangle block = new Rectangle();
                block.setMouseTransparent(true);
                blockNodes[i][j] = block;
                // v1 order: column by column, each block brought to the front, so later blocks cover earlier ones.
                blocks.getChildren().add(block);
            }
        }
        scratchArea.getStyleClass().add("scratchcard-area");
        scratchArea.setFill(Color.TRANSPARENT);
        context.root().getChildren().addAll(picture, blocks, scratchArea);

        // v1: each block reacts as soon as the gaze or the mouse enters it (no fixation).
        context.gaze().onGaze(scratchArea, (type, x, y) -> {
            if (type != GazeEventType.EXITED) {
                lookAt(x, y);
            }
        });
        newCard();
    }

    /** v1 {@code launch()}: a new picture under a full grid, laid out for the current size of the game area. */
    private void newCard() {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        grid.reset();
        cellWidth = width / SIZE;
        cellHeight = height / SIZE;

        // SDK gap: UserImages.random stretches the picture to the requested size and does not expose its natural
        // ratio, so the v1 layout below (full height, natural ratio, centred) currently gets the area's ratio and
        // fills it. It will follow the v1 layout as soon as the SDK provides a ratio-preserving decoding.
        Image image = pictures.random(width, height);
        PictureLayout layout = PictureLayout.of(image.getWidth(), image.getHeight(), width, height);
        picture.setX(layout.x());
        picture.setY(layout.y());
        picture.setWidth(layout.width());
        picture.setHeight(layout.height());
        picture.setFill(new ImagePattern(image));

        // v1 ignores BACKGROUND_ENABLED here: white blocks on a light background, black on a dark one.
        Color cover = context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? Color.WHITE : Color.BLACK;
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                Rectangle block = blockNodes[i][j];
                // width + 1, height + 1: no seam between the blocks (v1).
                block.setX(i * cellWidth);
                block.setY(j * cellHeight);
                block.setWidth(cellWidth + 1);
                block.setHeight(cellHeight + 1);
                block.setFill(cover);
                block.setVisible(true);
            }
        }
        scratchArea.setWidth(width);
        scratchArea.setHeight(height);
    }

    private void lookAt(double x, double y) {
        grid.cellAt(x, y, cellWidth, cellHeight).ifPresent(cell -> {
            hide(grid.scratch(cell.column(), cell.line()));
            if (grid.checkWin()) {
                hide(grid.clearAll());
                context.stats().goalReached();
                // v1 playWinTransition(0, clear + launch): a new card after the transition.
                context.celebrate(this::newCard);
            }
        });
    }

    private void hide(java.util.List<ScratchGrid.Cell> cells) {
        for (ScratchGrid.Cell cell : cells) {
            blockNodes[cell.column()][cell.line()].setVisible(false);
        }
    }
}
