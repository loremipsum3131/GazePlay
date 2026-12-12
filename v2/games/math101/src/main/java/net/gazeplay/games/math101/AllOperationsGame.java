package net.gazeplay.games.math101;

import net.gazeplay.games.math101.logic.MathGameType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/** v1 "Math101: All operations": see {@link MathBoard}. */
@GazePlayGame(id = "math101-all", legacyName = "Math101: All operations", category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS},
    priority = 1, variants = AllOperationsVariant.class, sharesResourcesWith = "math101")
public final class AllOperationsGame implements Game<AllOperationsVariant> {

    @Override
    public void start(GameContext context, AllOperationsVariant variant) {
        new MathBoard(context, MathGameType.ALL, variant.max()).start();
    }
}
