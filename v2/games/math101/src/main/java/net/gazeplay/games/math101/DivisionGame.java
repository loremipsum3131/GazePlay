package net.gazeplay.games.math101;

import net.gazeplay.games.math101.logic.MathGameType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/** v1 "Math101: Division": see {@link MathBoard}. */
@GazePlayGame(id = "math101-division", legacyName = "Math101: Division", category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS},
    priority = 2, variants = DivisionVariant.class, sharesResourcesWith = "math101")
public final class DivisionGame implements Game<DivisionVariant> {

    @Override
    public void start(GameContext context, DivisionVariant variant) {
        new MathBoard(context, MathGameType.DIVISION, variant.max()).start();
    }
}
