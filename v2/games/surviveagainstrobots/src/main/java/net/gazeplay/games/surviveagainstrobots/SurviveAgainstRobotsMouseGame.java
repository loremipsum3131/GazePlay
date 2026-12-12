package net.gazeplay.games.surviveagainstrobots;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Survive against robots, gaze version (v1 {@code SurviveAgainstRobotsMouse}): the player moves towards the point
 * looked at (or the mouse) and shoots at it, or automatically at the nearest robot. Same arena as
 * {@link SurviveAgainstRobotsGame}. Gameplay identical to v1.
 */
@GazePlayGame(id = "surviveagainstrobots-mouse", legacyName = "SurviveAgainstRobotsMouse",
    category = GameCategory.ACTION_REACTION, variants = SurviveAgainstRobotsMouseVariant.class,
    sharesResourcesWith = "surviveagainstrobots")
public final class SurviveAgainstRobotsMouseGame implements Game<SurviveAgainstRobotsMouseVariant> {

    @Override
    public void start(GameContext context, SurviveAgainstRobotsMouseVariant variant) {
        new ArenaBoard(context, true, variant.automatic(), variant.difficulty()).start();
    }
}
