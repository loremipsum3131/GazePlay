package net.gazeplay.games.egg;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Egg game (v1 {@code EggGame}): looking at the egg cracks it step by step until a chick hatches.
 * Gameplay identical to v1; {@link PersonalizeEggGame} hatches one of the user's pictures instead.
 */
@GazePlayGame(id = "egg", legacyName = "EggGame", category = GameCategory.SELECTION, variants = EggVariant.class)
public final class EggGame implements Game<EggVariant> {

    @Override
    public void start(GameContext context, EggVariant variant) {
        EggBoard.play(context, variant, false);
    }
}
