package net.gazeplay.games.trainswitches.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrainDispatcherTest {

    /** Departure times between {@code from} and {@code to}, polling every 10 ms (about one frame). */
    private static List<Long> departures(TrainDispatcher dispatcher, long from, long to) {
        List<Long> times = new ArrayList<>();
        for (long t = from; t <= to; t += 10) {
            if (dispatcher.poll(t)) {
                times.add(t);
            }
        }
        return times;
    }

    @Test
    void classicSendsTheFirstTrainAfterFiveSecondsThenEveryThreeUntilAllAreSent() {
        TrainDispatcher dispatcher = new TrainDispatcher(Mode.CLASSIC, 3, 0);
        assertThat(departures(dispatcher, 0, 30_000)).containsExactly(5000L, 8000L, 11_000L);
        assertThat(dispatcher.trainsSent()).isEqualTo(3);
    }

    @Test
    void theGameIsWonWhenAsManyTrainsAsChosenHaveArrivedRightOrWrong() {
        TrainDispatcher dispatcher = new TrainDispatcher(Mode.CLASSIC, 2, 0);
        departures(dispatcher, 0, 10_000);
        assertThat(dispatcher.arrived(false, 12_000)).isFalse();
        assertThat(dispatcher.arrived(true, 13_000)).isTrue();
        assertThat(dispatcher.correct()).isEqualTo(1);
        assertThat(dispatcher.reached()).isEqualTo(2);
    }

    @Test
    void uniqueSendsOneTrainAndTheNextOneWhenItArrives() {
        TrainDispatcher dispatcher = new TrainDispatcher(Mode.UNIQUE, 2, 0);
        assertThat(departures(dispatcher, 0, 20_000)).containsExactly(5000L);
        assertThat(dispatcher.arrived(true, 20_005)).isFalse();
        assertThat(departures(dispatcher, 20_010, 40_000)).containsExactly(20_010L);
        assertThat(dispatcher.arrived(false, 40_005)).isTrue();
        assertThat(departures(dispatcher, 40_010, 60_000)).isEmpty();
    }

    @Test
    void infiniteSendsAgainAfterAWrongStationThreeSecondsAfterTheLastDeparture() {
        TrainDispatcher dispatcher = new TrainDispatcher(Mode.INFINITE, 1, 0);
        assertThat(departures(dispatcher, 0, 6000)).containsExactly(5000L);
        // Wrong station 1 s after the departure: one more train to send, 3 s after the last departure.
        assertThat(dispatcher.arrived(false, 6000)).isFalse();
        assertThat(dispatcher.trainsToSend()).isEqualTo(2);
        assertThat(departures(dispatcher, 6010, 20_000)).containsExactly(8000L);
        // Long after: at once.
        assertThat(dispatcher.arrived(false, 20_000)).isFalse();
        assertThat(departures(dispatcher, 20_000, 30_000)).containsExactly(20_000L);
        assertThat(dispatcher.arrived(true, 30_000)).isTrue();
        assertThat(dispatcher.reached()).isEqualTo(3);
        assertThat(dispatcher.correct()).isEqualTo(1);
    }

    @Test
    void infiniteAddsATrainWithoutNewTimerWhileTrainsAreStillToSend() {
        TrainDispatcher dispatcher = new TrainDispatcher(Mode.INFINITE, 3, 0);
        assertThat(departures(dispatcher, 0, 7000)).containsExactly(5000L);
        dispatcher.arrived(false, 7000);
        assertThat(departures(dispatcher, 7010, 30_000)).containsExactly(8000L, 11_000L, 14_000L);
    }

    @Test
    void otherModesNeverSendAgainAfterAWrongStation() {
        for (Mode mode : List.of(Mode.CLASSIC, Mode.PAUSE)) {
            TrainDispatcher dispatcher = new TrainDispatcher(mode, 1, 0);
            departures(dispatcher, 0, 6000);
            assertThat(dispatcher.arrived(false, 6000)).isTrue();
            assertThat(departures(dispatcher, 6000, 20_000)).isEmpty();
        }
    }

    @Test
    void pauseStopsTheDeparturesUntilResumedThenKeepsTheThreeSecondRhythm() {
        TrainDispatcher dispatcher = new TrainDispatcher(Mode.PAUSE, 5, 0);
        assertThat(departures(dispatcher, 0, 9000)).containsExactly(5000L, 8000L);
        // A train reaches a switch 1 s after the last departure: pause.
        assertThat(dispatcher.trainAtSwitch(9000)).isTrue();
        assertThat(dispatcher.isPaused()).isTrue();
        assertThat(departures(dispatcher, 9010, 30_000)).isEmpty();
        // Resumed: the next train leaves 3 s after the last one, counting only the time before the pause.
        dispatcher.resume(30_000);
        assertThat(dispatcher.isPaused()).isFalse();
        assertThat(departures(dispatcher, 30_000, 36_000)).containsExactly(32_000L, 35_000L);
    }

    @Test
    void noNewPauseWithinThreeSecondsOfAResumptionNorWhilePaused() {
        TrainDispatcher dispatcher = new TrainDispatcher(Mode.PAUSE, 5, 0);
        departures(dispatcher, 0, 5000);
        assertThat(dispatcher.trainAtSwitch(5000)).isTrue();
        assertThat(dispatcher.trainAtSwitch(5100)).isFalse();
        dispatcher.resume(10_000);
        assertThat(dispatcher.trainAtSwitch(13_000)).isFalse();
        assertThat(dispatcher.trainAtSwitch(13_001)).isTrue();
    }

    @Test
    void resumingLongAfterTheLastDepartureSendsAtOnce() {
        TrainDispatcher dispatcher = new TrainDispatcher(Mode.PAUSE, 5, 0);
        departures(dispatcher, 0, 5000);
        // Paused 4 s after the last departure: more than 3 s, the next train leaves at the resumption.
        dispatcher.trainAtSwitch(9000);
        dispatcher.resume(20_000);
        assertThat(departures(dispatcher, 20_000, 20_100)).containsExactly(20_000L);
    }

    @Test
    void resumeOutsideAPauseDoesNothing() {
        TrainDispatcher dispatcher = new TrainDispatcher(Mode.PAUSE, 2, 0);
        dispatcher.resume(1000);
        assertThat(departures(dispatcher, 1000, 9000)).containsExactly(5000L, 8000L);
    }

    @Test
    void onlyThePauseModePauses() {
        for (Mode mode : List.of(Mode.CLASSIC, Mode.INFINITE, Mode.UNIQUE)) {
            TrainDispatcher dispatcher = new TrainDispatcher(mode, 2, 0);
            assertThat(dispatcher.trainAtSwitch(10_000)).isFalse();
        }
    }

    @Test
    void atLeastOneTrain() {
        assertThatThrownBy(() -> new TrainDispatcher(Mode.CLASSIC, 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
