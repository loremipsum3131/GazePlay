package net.gazeplay.games.spotthedifferences.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** v1 {@code Difference} handler: the first move more than 1000 ms after the entry finds the difference. */
class DifferenceGazeTest {

    @Test
    void theFirstMoveAfterOneSecondFindsTheDifference() {
        DifferenceGaze gaze = new DifferenceGaze();
        gaze.entered(5_000);

        assertThat(gaze.moved(5_010)).isFalse();
        assertThat(gaze.moved(5_999)).isFalse();
        // Strictly more than GAZE_TIME, as v1 (timeElapsed > GAZE_TIME).
        assertThat(gaze.moved(6_000)).isFalse();
        assertThat(gaze.moved(6_001)).isTrue();
    }

    @Test
    void foundOncePerEntry() {
        DifferenceGaze gaze = new DifferenceGaze();
        gaze.entered(0);
        assertThat(gaze.moved(1_500)).isTrue();

        // v1 resets its timer: later moves of the same visit find nothing.
        assertThat(gaze.moved(3_000)).isFalse();
        assertThat(gaze.moved(10_000)).isFalse();
    }

    @Test
    void leavingCancelsAndEnteringAgainStartsAgain() {
        DifferenceGaze gaze = new DifferenceGaze();
        gaze.entered(0);
        assertThat(gaze.moved(900)).isFalse();
        gaze.exited();
        assertThat(gaze.moved(1_500)).isFalse();

        gaze.entered(2_000);
        assertThat(gaze.moved(2_900)).isFalse();
        assertThat(gaze.moved(3_001)).isTrue();
    }

    @Test
    void timeWithoutMoveFindsNothing() {
        DifferenceGaze gaze = new DifferenceGaze();
        assertThat(gaze.moved(5_000)).isFalse();

        // Only a move finds the difference: a gaze (or a mouse) that stays still sends none.
        gaze.entered(0);
        assertThat(gaze.moved(1_000_000)).isTrue();
    }

    @Test
    void theTimeDoesNotDependOnTheFixationLength() {
        assertThat(DifferenceGaze.GAZE_TIME_MILLIS).isEqualTo(1000);
    }
}
