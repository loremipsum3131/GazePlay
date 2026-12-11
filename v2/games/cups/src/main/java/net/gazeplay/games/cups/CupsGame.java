package net.gazeplay.games.cups;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Cups and balls (v1 {@code CupsAndBalls}, package {@code cups}): a red ball is shown under a cup, the cups are
 * shuffled, then the player looks at the cup hiding the ball. A wrong cup opens; the right one reveals the ball
 * (one point), opens the others, and a new round starts after the win transition. Gameplay identical to v1.
 */
@GazePlayGame(id = "cups", legacyName = "CupsBalls", category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = CupsVariant.class)
public final class CupsGame implements Game<CupsVariant> {

    @Override
    public void start(GameContext context, CupsVariant variant) {
        new CupsBoard(context, variant.cups()).start();
    }
}
