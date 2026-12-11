package net.gazeplay.games.shooter;

import net.gazeplay.games.shooter.logic.Theme;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * Shoot the Biboules (v1 {@code ShootTheBiboules}): biboules keep escaping from a moving cage; looking at one
 * shoots it. Gameplay identical to v1 ({@code shooter.ShooterGame} with {@code "biboule"}); {@link RobotsGame} is
 * the same game with robots.
 */
@GazePlayGame(id = "shooter", legacyName = "ShootTheBiboules", category = GameCategory.ACTION_REACTION)
public final class ShooterGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        ShooterBoard.play(context, Theme.BIBOULES);
    }
}
