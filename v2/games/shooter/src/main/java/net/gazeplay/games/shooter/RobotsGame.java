package net.gazeplay.games.shooter;

import net.gazeplay.games.shooter.logic.Theme;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * Shoot the Robots (v1 {@code ShootTheRobots}): {@link ShooterGame} with robots. Its pictures and sounds, all
 * different from the biboules' ones, are in {@code games/shooter-robots/}.
 */
@GazePlayGame(id = "shooter-robots", legacyName = "ShootTheRobots", category = GameCategory.ACTION_REACTION)
public final class RobotsGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        ShooterBoard.play(context, Theme.ROBOTS);
    }
}
