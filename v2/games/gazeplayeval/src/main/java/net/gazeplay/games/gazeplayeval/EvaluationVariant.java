package net.gazeplay.games.gazeplayeval;

import net.gazeplay.sdk.UserFolderVariant;

/** v1 {@code GazeplayEvalVariantGenerator}: one variant per folder of {@code <files directory>/evals/}. */
public enum EvaluationVariant implements UserFolderVariant {
    /** The evaluation chosen among the user's folders. */
    EVALUATION;

    /** Folder of the evaluations, in the user's files directory (v1 {@code FILE_DIR/evals}). */
    public static final String EVALS = "evals";

    @Override
    public String userFolder() {
        return EVALS;
    }
}
