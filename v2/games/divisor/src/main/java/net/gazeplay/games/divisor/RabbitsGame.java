package net.gazeplay.games.divisor;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * Rabbits (v1 {@code Rabbits}): {@link DivisorGame} with rabbits on a meadow (when the background is enabled).
 * Its pictures are in {@code games/divisor-rabbits/}; Divisor itself has no picture of its own.
 */
@GazePlayGame(id = "divisor-rabbits", legacyName = "Rabbits", category = GameCategory.ACTION_REACTION)
public final class RabbitsGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        DivisorBoard.play(context, true);
    }
}
