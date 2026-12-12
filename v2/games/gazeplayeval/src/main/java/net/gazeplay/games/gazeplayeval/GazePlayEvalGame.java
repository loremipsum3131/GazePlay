package net.gazeplay.games.gazeplayeval;

import net.gazeplay.games.gazeplayeval.logic.Evaluation;
import net.gazeplay.games.gazeplayeval.logic.EvaluationFile;
import net.gazeplay.games.gazeplayeval.logic.EvaluationSettings;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.UserFiles;

import java.util.Optional;

/**
 * Launch an evaluation (v1 {@code GazePlayEval}): an evaluation prepared by a caregiver in
 * {@code <files directory>/evals/<name>/} ({@code config.json}, {@code images/}, {@code sounds/}), item after item
 * ({@link EvaluationBoard}), then a results report in the profile's statistics (ADR-0015: without the person's
 * identity; nothing when the profile records no statistics).
 * <p>
 * The v1 settings of the evaluations ({@code TRANSITION_TIME}, {@code DELAY_BEFORE_SELECTION_TIME},
 * {@code QUESTION_TIME_ENABLED}, {@code QUESTION_TIME}, {@code COLUMNAR_IMAGES_ENABLED}, {@code FEEDBACK}) are not
 * v2 settings yet: their v1 defaults apply ({@link EvaluationSettings#V1_DEFAULTS}).
 */
@GazePlayGame(id = "gazeplayeval", legacyName = "GazePlayEval",
    category = {GameCategory.SELECTION, GameCategory.MEMORIZATION}, variants = EvaluationVariant.class)
public final class GazePlayEvalGame implements Game<EvaluationVariant> {

    static final String CONFIG = "config.json";

    @Override
    public void start(GameContext context, EvaluationVariant variant) {
        EvaluationBoard board;
        Optional<String> folder = context.variantFolder();
        if (folder.isEmpty()) {
            board = new EvaluationBoard(context, EvaluationSettings.V1_DEFAULTS, EvaluationMedia.resources(context),
                false);
            board.showMessage(context.translations().text("error.noEvaluation"));
            return;
        }
        String name = folder.get();
        UserFiles files = context.userFiles(EvaluationVariant.EVALS);
        board = new EvaluationBoard(context, EvaluationSettings.V1_DEFAULTS,
            EvaluationMedia.userFolder(files, name), true);
        files.readText(name + "/" + CONFIG, text -> {
            if (text.isEmpty()) {
                board.showMessage(context.translations().text("error.configMissing", name));
                return;
            }
            Evaluation evaluation;
            try {
                evaluation = EvaluationFile.parse(text.get());
            } catch (EvaluationFile.InvalidEvaluationException e) {
                EvaluationBoard.LOG.log(System.Logger.Level.WARNING, "Unusable evaluation {0}: {1}", name,
                    e.getMessage());
                board.showMessage(context.translations().text("error.config", name, e.getMessage()));
                return;
            }
            board.start(evaluation);
        });
    }
}
