package net.gazeplay.games.blocs;

import net.gazeplay.games.blocs.logic.BlocsRules;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * Scratch card (v1 {@code ScratchCard}, which ran {@code blocs.Blocs(100, 100, colors = false, 0.6f, useTrail =
 * true)}): a picture is hidden under 100 x 100 blocks of the background colour; the gaze scratches them away in a
 * disc around it; once 60 % are gone, the whole picture shows, the win transition plays and a new card starts.
 */
@GazePlayGame(id = "blocs-scratchcard", legacyName = "ScratchCard", category = GameCategory.ACTION_REACTION,
    sharesResourcesWith = "blocs")
public final class ScratchCardGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        new BlocsBoard(BlocsRules.SCRATCH_CARD).start(context);
    }
}
