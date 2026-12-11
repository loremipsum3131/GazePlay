package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Find the odd one out (v1 {@code FindTheOddOneOut}): every card but one shows the same kind of thing; find
 * the other one.
 * Rules, texts, sounds and timing of v1; see {@link WhereIsItBoard}.
 */
@GazePlayGame(id = "whereisit-odd-one-out", legacyName = "FindTheOddOneOut",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LOGIC_MATHS},
    variants = OddOneOutVariant.class, sharesResourcesWith = "whereisit")
public final class FindTheOddOneOutGame implements Game<OddOneOutVariant> {

    @Override
    public void start(GameContext context, OddOneOutVariant variant) {
        new WhereIsItBoard(context, variant).start();
    }
}
