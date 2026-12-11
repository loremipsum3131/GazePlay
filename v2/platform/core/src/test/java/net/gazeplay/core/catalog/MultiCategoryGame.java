package net.gazeplay.core.catalog;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/** A game in several categories, with v1 menu priorities. */
@GazePlayGame(id = "multi-game", category = {GameCategory.MEMORIZATION, GameCategory.SELECTION}, priority = 3,
    absolutePriority = 1)
public final class MultiCategoryGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        context.endGame();
    }
}
