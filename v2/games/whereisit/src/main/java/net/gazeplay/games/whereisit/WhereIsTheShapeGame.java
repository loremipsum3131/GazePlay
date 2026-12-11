package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Where is the shape? (v1 {@code WhereIsTheShape}): find the shape named by the question.
 * Rules, texts, sounds and timing of v1; see {@link WhereIsItBoard}.
 */
@GazePlayGame(id = "whereisit-shape", legacyName = "WhereIsTheShape",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION, GameCategory.LOGIC_MATHS},
    variants = ShapeVariant.class, sharesResourcesWith = "whereisit")
public final class WhereIsTheShapeGame implements Game<ShapeVariant> {

    @Override
    public void start(GameContext context, ShapeVariant variant) {
        new WhereIsItBoard(context, variant).start();
    }
}
