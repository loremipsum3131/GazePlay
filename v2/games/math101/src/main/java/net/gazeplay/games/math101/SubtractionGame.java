package net.gazeplay.games.math101;

import net.gazeplay.games.math101.logic.MathGameType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/** v1 "Math101: Substraction": see {@link MathBoard}. */
@GazePlayGame(id = "math101-subtraction", legacyName = "Math101: Substraction", category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS},
    priority = 4, variants = SubtractionVariant.class, sharesResourcesWith = "math101")
public final class SubtractionGame implements Game<SubtractionVariant> {

    @Override
    public void start(GameContext context, SubtractionVariant variant) {
        new MathBoard(context, MathGameType.SUBTRACTION, variant.max()).start();
    }
}
