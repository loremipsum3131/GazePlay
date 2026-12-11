package net.gazeplay.sdk;

import javafx.beans.property.ReadOnlyIntegerProperty;

/** Statistics of the current session (v1 {@code Stats}: goals to reach / goals reached). */
public interface GameStats {

    /** Declares that {@code count} more goals are expected. */
    void addGoalsToReach(int count);

    /** Records a reached goal (a hit, a correct selection...). */
    void goalReached();

    /** Number of goals reached so far. */
    ReadOnlyIntegerProperty goalsReachedProperty();

    /** Number of goals expected so far. */
    int goalsToReach();
}
