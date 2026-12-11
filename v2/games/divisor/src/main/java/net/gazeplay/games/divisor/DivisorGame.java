package net.gazeplay.games.divisor;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * Divisor (v1 {@code Divisor}): one of the user's portraits bounces across the screen; looking at it splits it
 * into two smaller ones, down to fifteen pictures in all. Gameplay identical to v1; {@link RabbitsGame} is the
 * same game with rabbits.
 */
@GazePlayGame(id = "divisor", legacyName = "Divisor", category = GameCategory.ACTION_REACTION)
public final class DivisorGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        DivisorBoard.play(context, false);
    }
}
