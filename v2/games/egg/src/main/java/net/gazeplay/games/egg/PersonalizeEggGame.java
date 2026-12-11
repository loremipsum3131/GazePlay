package net.gazeplay.games.egg;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Personalized egg game (v1 {@code PersonalizeEggGame}): {@link EggGame} where the egg hatches a random picture
 * of the user's {@code blocs} folder (or GazePlay's default pictures). Shares the shells, sounds and variant names
 * of {@code games/egg/}; has its own thumbnail and name.
 */
@GazePlayGame(id = "egg-personalize", legacyName = "PersonalizeEggGame", category = GameCategory.SELECTION,
    variants = EggVariant.class, sharesResourcesWith = "egg")
public final class PersonalizeEggGame implements Game<EggVariant> {

    @Override
    public void start(GameContext context, EggVariant variant) {
        EggBoard.play(context, variant, true);
    }
}
