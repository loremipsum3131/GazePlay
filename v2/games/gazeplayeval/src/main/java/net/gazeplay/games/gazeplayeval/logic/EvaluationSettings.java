package net.gazeplay.games.gazeplayeval.logic;

import java.time.Duration;

/**
 * The v1 settings of the evaluations ({@code Configuration}): not in the v2 settings yet, so the game uses their v1
 * default values ({@link #V1_DEFAULTS}).
 *
 * @param transition           {@code TRANSITION_TIME}: from both pictures seen to the question, and between items
 * @param delayBeforeSelection {@code DELAY_BEFORE_SELECTION_TIME}: from the pictures shown again to the choice
 * @param questionTimeEnabled  {@code QUESTION_TIME_ENABLED}: the pictures come back by themselves after
 *                             {@code questionTime}; otherwise the caregiver brings them back with an arrow key
 * @param questionTime         {@code QUESTION_TIME}
 * @param columnar             {@code COLUMNAR_IMAGES_ENABLED}: pictures one above the other
 * @param feedback             {@code FEEDBACK}: mark of a picture seen
 */
public record EvaluationSettings(Duration transition, Duration delayBeforeSelection, boolean questionTimeEnabled,
                                 Duration questionTime, boolean columnar, Feedback feedback) {

    /** v1 {@code Feedback}. */
    public enum Feedback {
        /** No mark. */
        NOTHING,
        /** A small black disc at the top left of the picture. */
        STANDARD,
        /** A red frame. */
        FRAMED
    }

    /** v1 defaults: 2000 ms, 1000 ms, no question time (5000 ms), pictures side by side, standard feedback. */
    public static final EvaluationSettings V1_DEFAULTS = new EvaluationSettings(Duration.ofSeconds(2),
        Duration.ofSeconds(1), false, Duration.ofSeconds(5), false, Feedback.STANDARD);
}
