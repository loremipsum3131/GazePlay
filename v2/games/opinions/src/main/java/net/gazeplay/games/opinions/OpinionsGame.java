package net.gazeplay.games.opinions;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Opinions (v1 {@code OpinionsGame}): a picture of the user's {@code images/opinions} folder (or a default picture)
 * fills the screen; looking at a button (thumb up, thumb down, no opinion; or yes / no, placed according to the
 * variant) shows another picture. After ten pictures, the win transition, then the end of the round. The answers
 * are not recorded, as in v1: only the number of answers counts in the statistics.
 */
@GazePlayGame(id = "opinions", legacyName = "Opinions", category = GameCategory.SELECTION,
    variants = OpinionsVariant.class)
public final class OpinionsGame implements Game<OpinionsVariant> {

    @Override
    public void start(GameContext context, OpinionsVariant variant) {
        new OpinionsBoard(context, variant).start();
    }
}
