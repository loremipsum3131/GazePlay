package net.gazeplay.games.blocs;

import net.gazeplay.games.blocs.logic.BlocsRules;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Blocks (v1 {@code Blocks}, which ran {@code blocs.Blocs(n, n, colors = true, 1, useTrail = false)}): a picture is
 * hidden under n x n blocks of random colours; each block disappears as soon as the gaze enters it; once all are
 * gone, the win transition plays and a new picture starts.
 */
@GazePlayGame(id = "blocs", legacyName = "Blocks", category = GameCategory.ACTION_REACTION,
    variants = BlocsVariant.class)
public final class BlocsGame implements Game<BlocsVariant> {

    @Override
    public void start(GameContext context, BlocsVariant variant) {
        new BlocsBoard(BlocsRules.blocks(variant.size())).start(context);
    }
}
