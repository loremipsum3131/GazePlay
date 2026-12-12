package net.gazeplay.games.math101;

import net.gazeplay.games.math101.logic.MathGameType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/** v1 "Math101: Addition": see {@link MathBoard}. */
@GazePlayGame(id = "math101", legacyName = "Math101: Addition", category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS},
    priority = 5, variants = AdditionVariant.class)
public final class AdditionGame implements Game<AdditionVariant> {

    @Override
    public void start(GameContext context, AdditionVariant variant) {
        new MathBoard(context, MathGameType.ADDITION, variant.max()).start();
    }
}
