package net.gazeplay.games.spotthedifferences;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

/**
 * Spot the Difference (v1 {@code SpotTheDifferences}, name code {@code SpotDifference}): two pictures side by side;
 * looking at a difference for a second circles it in red on both pictures. Finding all the differences of a puzzle
 * ends the round with the win transition; the "next" button skips to the next puzzle. No variant.
 */
@GazePlayGame(id = "spotthedifferences", legacyName = "SpotDifference",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LOGIC_MATHS})
public final class SpotTheDifferencesGame implements Game<NoVariant> {

    @Override
    public void start(GameContext context, NoVariant variant) {
        new SpotTheDifferencesBoard(context).start();
    }
}
