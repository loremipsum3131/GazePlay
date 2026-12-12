package net.gazeplay.games.surviveagainstrobots;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Survive against robots (v1 {@code SurviveAgainstRobots}): the player moves with the arrow keys and shoots the
 * robots, in the direction of the keys or automatically at the nearest one. Gameplay identical to v1.
 */
@GazePlayGame(id = "surviveagainstrobots", legacyName = "SurviveAgainstRobots",
    category = GameCategory.ACTION_REACTION, variants = SurviveAgainstRobotsVariant.class)
public final class SurviveAgainstRobotsGame implements Game<SurviveAgainstRobotsVariant> {

    @Override
    public void start(GameContext context, SurviveAgainstRobotsVariant variant) {
        new ArenaBoard(context, false, variant.automatic(), variant.difficulty()).start();
    }
}
