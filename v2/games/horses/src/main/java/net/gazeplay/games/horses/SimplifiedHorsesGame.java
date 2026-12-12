package net.gazeplay.games.horses;

import net.gazeplay.games.horses.logic.Boards;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/** v1 "Horses Simplified": one pawn per team on a smaller board (see {@link HorsesBoard}). */
@GazePlayGame(id = "horses-simplified", legacyName = "Horses Simplified",
    category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS}, variants = HorsesVariant.class,
    sharesResourcesWith = "horses")
public final class SimplifiedHorsesGame implements Game<HorsesVariant> {

    @Override
    public void start(GameContext context, HorsesVariant variant) {
        new HorsesBoard(context, Boards.Kind.SIMPLIFIED, variant.players()).start();
    }
}
