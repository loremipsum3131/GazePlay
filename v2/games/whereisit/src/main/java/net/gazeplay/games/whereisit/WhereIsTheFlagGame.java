package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Where is the flag? (v1 {@code WhereIsTheFlag}): find the flag of the country named by the question.
 * Rules, texts, sounds and timing of v1; see {@link WhereIsItBoard}.
 */
@GazePlayGame(id = "whereisit-flag", legacyName = "WhereIsTheFlag",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = FlagVariant.class, sharesResourcesWith = "whereisit")
public final class WhereIsTheFlagGame implements Game<FlagVariant> {

    @Override
    public void start(GameContext context, FlagVariant variant) {
        new WhereIsItBoard(context, variant).start();
    }
}
