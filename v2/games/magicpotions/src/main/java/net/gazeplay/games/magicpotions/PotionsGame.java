package net.gazeplay.games.magicpotions;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * Magic potions (v1 {@code MagicPotions}, package {@code magicpotions}): a customer asks for a coloured potion;
 * the player looks at the red, yellow and blue potions to pour the colours that make it into the cauldron. The
 * right mix wins the round (one point, win transition); a wrong colour makes the cauldron explode. A new
 * request follows. Gameplay identical to v1.
 */
@GazePlayGame(id = "magicpotions", legacyName = "Potions",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LOGIC_MATHS})
public final class PotionsGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        new PotionsBoard(context).start();
    }
}
