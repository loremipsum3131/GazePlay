package net.gazeplay.games.bubbles;

import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

import java.util.ArrayList;
import java.util.List;

/**
 * Colored bubbles (v1 {@code ColoredBubbles}): ten bubbles cross the screen, looking at one pops it. When the
 * background is enabled, a picture hidden behind a 6 x 6 grid of black blocks is revealed one block per pop.
 * Gameplay identical to v1; {@link PortraitBubblesGame} is the same game with pictures.
 */
@GazePlayGame(id = "bubbles", legacyName = "ColoredBubbles", category = GameCategory.ACTION_REACTION,
    variants = BubblesVariant.class)
public final class BubblesGame implements Game<BubblesVariant> {

    private static final int BUBBLE_COUNT = 10;
    private static final int GRID_SIZE = 6;
    private static final String[] BACKGROUNDS = {
        "images/underwater-treasures.jpg", "images/inhabited-ocean.png", "images/empty-ocean.png"};

    @Override
    public void start(GameContext context, BubblesVariant variant) {
        play(context, variant, BubbleLook.COLOR);
    }

    /** Starts the game with bubbles of the given look (shared by the colour and portrait games). */
    static void play(GameContext context, BubblesVariant variant, BubbleLook look) {
        List<Rectangle> blocks = new ArrayList<>();
        if (context.settings().backgroundEnabled()) {
            addBackground(context, blocks);
        }
        for (int i = 0; i < BUBBLE_COUNT; i++) {
            new Bubble(context, variant, look, blocks).addTo(context.root());
        }
        context.stats().addGoalsToReach(1);
    }

    private static void addBackground(GameContext context, List<Rectangle> blocks) {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        Rectangle picture = new Rectangle(0, 0, width, height);
        // v1: index 1 and 2 are the oceans, anything else the treasures.
        int index = context.random().nextInt(3);
        picture.setFill(new ImagePattern(context.assets().image(BACKGROUNDS[index], width, height)));
        picture.setOpacity(context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? 0.1 : 1);
        context.root().getChildren().add(picture);

        double blockWidth = width / GRID_SIZE;
        double blockHeight = height / GRID_SIZE;
        for (int column = 0; column < GRID_SIZE; column++) {
            for (int line = 0; line < GRID_SIZE; line++) {
                // +1 avoids hairline gaps between blocks.
                Rectangle block = new Rectangle(column * blockWidth, line * blockHeight, blockWidth + 1, blockHeight + 1);
                block.setFill(Color.BLACK);
                block.setMouseTransparent(true);
                context.root().getChildren().add(block);
                blocks.add(block);
            }
        }
    }
}
