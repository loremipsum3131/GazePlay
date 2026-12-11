package net.gazeplay.sdk;

import javafx.beans.property.ReadOnlyIntegerProperty;

/**
 * Statistics of the current session (v1 {@code Stats}: goals to reach, goals reached, mistakes). The application
 * records them with the gaze positions and the times of the goals, and saves them when the game ends.
 */
public interface GameStats {

    /** Declares that {@code count} more goals are expected. */
    void addGoalsToReach(int count);

    /** Records a reached goal (a hit, a correct selection...). */
    void goalReached();

    /** Records a mistake (a wrong selection, a wrong answer...), as v1 {@code incrementNumberOfMistakes}. */
    void mistake();

    /** Number of goals reached so far. */
    ReadOnlyIntegerProperty goalsReachedProperty();

    /** Number of goals expected so far. */
    int goalsToReach();
}
