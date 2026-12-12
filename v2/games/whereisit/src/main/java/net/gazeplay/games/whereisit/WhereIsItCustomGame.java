package net.gazeplay.games.whereisit;

import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;

/**
 * Where is it? (v1 {@code WhereIsIt}, type {@code CUSTOMIZED}): the "Where is it?" game with the caregiver's
 * pictures, questions, spoken questions and pictograms (see {@link CustomRounds}), in the v1 grids. The folder is
 * chosen on the variant screen among {@code <files directory>/whereisit/}, or is the v1 one
 * ({@code WHERE_IS_IT_DIR}). Rules, timing, gaze and statistics of the other WhereIsIt games; see
 * {@link WhereIsItBoard}.
 */
@GazePlayGame(id = "whereisit-custom", legacyName = "WhereIsIt",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION},
    variants = CustomVariant.class, sharesResourcesWith = "whereisit")
public final class WhereIsItCustomGame implements Game<CustomVariant> {

    @Override
    public void start(GameContext context, CustomVariant variant) {
        new WhereIsItBoard(context, variant.rows(), variant.columns(), false, new CustomRounds(context)).start();
    }
}
