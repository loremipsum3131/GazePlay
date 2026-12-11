package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Where is the number? (v1 {@code WhereIsTheNumber}): find the digit named by the question.
 * Rules, texts, sounds and timing of v1; see {@link WhereIsItBoard}.
 */
@GazePlayGame(id = "whereisit-number", legacyName = "WhereIsTheNumber",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LOGIC_MATHS, GameCategory.LITERACY},
    variants = NumberVariant.class, sharesResourcesWith = "whereisit")
public final class WhereIsTheNumberGame implements Game<NumberVariant> {

    @Override
    public void start(GameContext context, NumberVariant variant) {
        new WhereIsItBoard(context, variant).start();
    }
}
