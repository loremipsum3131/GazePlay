package net.gazeplay.games.math101;

import net.gazeplay.games.math101.logic.MathGameType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/** v1 "Math101: Multiplication": see {@link MathBoard}. */
@GazePlayGame(id = "math101-multiplication", legacyName = "Math101: Multiplication", category = {GameCategory.SELECTION, GameCategory.LOGIC_MATHS},
    priority = 3, variants = MultiplicationVariant.class, sharesResourcesWith = "math101")
public final class MultiplicationGame implements Game<MultiplicationVariant> {

    @Override
    public void start(GameContext context, MultiplicationVariant variant) {
        new MathBoard(context, MathGameType.MULTIPLICATION, variant.max()).start();
    }
}
