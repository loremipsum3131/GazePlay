package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Where is the letter? (v1 {@code WhereIsTheLetter}): find the letter named by the question.
 * Rules, texts, sounds and timing of v1; see {@link WhereIsItBoard}.
 */
@GazePlayGame(id = "whereisit-letter", legacyName = "WhereIsTheLetter",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LITERACY},
    variants = LetterVariant.class, sharesResourcesWith = "whereisit")
public final class WhereIsTheLetterGame implements Game<LetterVariant> {

    @Override
    public void start(GameContext context, LetterVariant variant) {
        new WhereIsItBoard(context, variant).start();
    }
}
