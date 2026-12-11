package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Where is the colour? (v1 {@code WhereIsTheColor}): find the colour named by the question.
 * Rules, texts, sounds and timing of v1; see {@link WhereIsItBoard}.
 */
@GazePlayGame(id = "whereisit-color", legacyName = "WhereIsTheColor",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = ColorVariant.class, sharesResourcesWith = "whereisit")
public final class WhereIsTheColorGame implements Game<ColorVariant> {

    @Override
    public void start(GameContext context, ColorVariant variant) {
        new WhereIsItBoard(context, variant).start();
    }
}
