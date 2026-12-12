package net.gazeplay.games.horses;

import net.gazeplay.games.horses.logic.Boards;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/** v1 "Horses": four pawns per team on the large board (see {@link HorsesBoard}). */
@GazePlayGame(id = "horses", legacyName = "Horses", category = {GameCategory.MULTIMEDIA, GameCategory.SELECTION},
    variants = HorsesVariant.class)
public final class HorsesGame implements Game<HorsesVariant> {

    @Override
    public void start(GameContext context, HorsesVariant variant) {
        new HorsesBoard(context, Boards.Kind.CLASSIC, variant.players()).start();
    }
}
