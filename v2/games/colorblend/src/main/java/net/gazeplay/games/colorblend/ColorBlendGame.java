package net.gazeplay.games.colorblend;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * Color blend (v1 {@code colorblend}, package {@code colorblend}): looking at a colour of the palette fills the big
 * circle with it, each next colour is blended into the circle's colour, and looking at the glass empties the
 * circle. No goal and no end, as in v1.
 */
@GazePlayGame(id = "colorblend", legacyName = "colorblend", category = GameCategory.SELECTION)
public final class ColorBlendGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        new ColorBlendBoard(context).start();
    }
}
