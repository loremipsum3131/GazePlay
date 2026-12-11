package net.gazeplay.core.session;

import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import net.gazeplay.sdk.GameStats;

/** Statistics of one game session (persistence comes with the v2 stats format, ROADMAP phase 5). */
public final class SessionStats implements GameStats {

    private final ReadOnlyIntegerWrapper goalsReached = new ReadOnlyIntegerWrapper(this, "goalsReached");
    private int goalsToReach;

    @Override
    public void addGoalsToReach(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative: " + count);
        }
        goalsToReach += count;
    }

    @Override
    public void goalReached() {
        goalsReached.set(goalsReached.get() + 1);
    }

    @Override
    public ReadOnlyIntegerProperty goalsReachedProperty() {
        return goalsReached.getReadOnlyProperty();
    }

    @Override
    public int goalsToReach() {
        return goalsToReach;
    }
}
