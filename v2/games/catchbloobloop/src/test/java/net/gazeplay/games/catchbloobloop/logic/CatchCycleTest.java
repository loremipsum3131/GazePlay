package net.gazeplay.games.catchbloobloop.logic;

import net.gazeplay.games.catchbloobloop.logic.CatchCycle.Phase;
import org.junit.jupiter.api.Test;

import static net.gazeplay.sdk.GazeChannel.EYE_TRACKER;
import static net.gazeplay.sdk.GazeChannel.POINTER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatchCycleTest {

    @Test
    void aFullCycleTickleCatchLeaveHideAppear() {
        CatchCycle cycle = new CatchCycle();
        assertThat(cycle.phase()).isEqualTo(Phase.HIDDEN);
        assertThat(cycle.tickle()).isFalse();

        cycle.appear();
        assertThat(cycle.phase()).isEqualTo(Phase.WAITING);
        assertThat(cycle.armed()).isTrue();

        cycle.gazeOn(EYE_TRACKER);
        assertThat(cycle.tickle()).isTrue();
        assertThat(cycle.phase()).isEqualTo(Phase.TICKLED);
        assertThat(cycle.tickle()).as("already tickled").isFalse();
        assertThat(cycle.complete()).isTrue();
        assertThat(cycle.phase()).isEqualTo(Phase.CAUGHT);
        assertThat(cycle.complete()).as("caught once").isFalse();

        cycle.leave();
        assertThat(cycle.phase()).isEqualTo(Phase.LEAVING);
        cycle.hide();
        assertThat(cycle.phase()).isEqualTo(Phase.HIDDEN);
        assertThat(cycle.armed()).isFalse();
        assertThat(cycle.catchable()).isFalse();
    }

    @Test
    void aGlanceThatStopsBeforeTheEndGoesBackToWaiting() {
        CatchCycle cycle = new CatchCycle();
        cycle.appear();
        assertThat(cycle.tickle()).isTrue();
        assertThat(cycle.stopTickling()).isTrue();
        assertThat(cycle.phase()).isEqualTo(Phase.WAITING);
        assertThat(cycle.stopTickling()).isFalse();
        assertThat(cycle.catchable()).isTrue();
    }

    @Test
    void appearingUnderAGazeArmsOnlyOnceEveryChannelHasLeft() {
        CatchCycle cycle = new CatchCycle();
        // Gaze and pointer rest where he is about to appear.
        cycle.gazeOn(EYE_TRACKER);
        cycle.gazeOn(POINTER);
        cycle.appear();
        assertThat(cycle.armed()).isFalse();
        assertThat(cycle.tickle()).isFalse();
        assertThat(cycle.complete()).as("a fixation of the resting gaze").isFalse();
        assertThat(cycle.phase()).isEqualTo(Phase.WAITING);

        cycle.gazeOff(EYE_TRACKER);
        assertThat(cycle.armed()).as("the pointer still rests on him").isFalse();
        cycle.gazeOff(POINTER);
        assertThat(cycle.armed()).isTrue();

        cycle.gazeOn(EYE_TRACKER);
        assertThat(cycle.tickle()).isTrue();
        assertThat(cycle.complete()).isTrue();
    }

    @Test
    void aGazeThatLeftWhileHeWasHiddenDoesNotDisarmHim() {
        CatchCycle cycle = new CatchCycle();
        cycle.gazeOn(EYE_TRACKER);
        cycle.gazeOff(EYE_TRACKER);
        assertThat(cycle.armed()).as("hidden: never armed").isFalse();
        cycle.appear();
        assertThat(cycle.armed()).isTrue();
    }

    @Test
    void aGazeArrivingAfterTheAppearanceCatchesHim() {
        CatchCycle cycle = new CatchCycle();
        cycle.appear();
        cycle.gazeOn(POINTER);
        assertThat(cycle.complete()).as("without a tickle first (no progress seen)").isTrue();
    }

    @Test
    void phasesMustFollowEachOther() {
        CatchCycle cycle = new CatchCycle();
        assertThatThrownBy(cycle::leave).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(cycle::hide).isInstanceOf(IllegalStateException.class);
        cycle.appear();
        assertThatThrownBy(cycle::appear).isInstanceOf(IllegalStateException.class);
    }
}
