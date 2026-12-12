package net.gazeplay.games.gazeplayeval;

import net.gazeplay.games.gazeplayeval.logic.Evaluation;
import net.gazeplay.games.gazeplayeval.logic.EvaluationSettings;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;

import java.util.List;

/**
 * Test your configuration (v1 {@code GazePlayEvalTest}): the evaluation run on two items of the game's resources,
 * without results report. v1 read each item's folder ({@code images/01}, {@code 02}): the picture whose name
 * contains "First" goes first, the one whose name contains "Correct" is the right one; the items are given here as
 * v1 read them.
 */
@GazePlayGame(id = "gazeplayeval-test", legacyName = "GazePlayEvalTest",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION}, variants = NoVariant.class,
    sharesResourcesWith = "gazeplayeval")
public final class GazePlayEvalTestGame implements Game<NoVariant> {

    /** The two items of v1 {@code data/gazeplayEvalTest}. */
    static final Evaluation DEMONSTRATION = new Evaluation("Test", false, List.of(
        new Evaluation.Item("01/VoitureFalseFirst.jpg", "", "01/VeloCorrectSecond.jpg", "", "01-Velo.mp3", "", false,
            ""),
        new Evaluation.Item("02/OursCorrectFirst.jpg", "", "02/CeriseFalseSecond.jpg", "", "02-Ours.mp3", "", true,
            "")),
        List.of());

    @Override
    public void start(GameContext context, NoVariant variant) {
        new EvaluationBoard(context, EvaluationSettings.V1_DEFAULTS, EvaluationMedia.resources(context), false)
            .start(DEMONSTRATION);
    }
}
