package net.gazeplay.games.catchbloobloop;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Catch BlooBloop! The mascot pops up somewhere on the screen with a cheeky face. Looking at him tickles him (he
 * laughs and wriggles, little notes rise with the gauge); a complete fixation catches him: he celebrates, vanishes
 * with a "blop" and reappears elsewhere, far away, with a new face. No time limit, no failure, no negative emotion.
 * First pilot game of the BlooBloop mascot (ADR-0016).
 */
@GazePlayGame(id = "catchbloobloop", category = GameCategory.ACTION_REACTION, variants = CatchBlooBloopVariant.class)
public final class CatchBlooBloopGame implements Game<CatchBlooBloopVariant> {

    @Override
    public void start(GameContext context, CatchBlooBloopVariant variant) {
        new BlooBloopHunt(context, variant).start();
    }
}
