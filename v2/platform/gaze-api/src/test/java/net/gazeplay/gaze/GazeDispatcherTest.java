package net.gazeplay.gaze;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static net.gazeplay.gaze.GazeEventType.ENTERED;
import static net.gazeplay.gaze.GazeEventType.EXITED;
import static net.gazeplay.gaze.GazeEventType.MOVED;
import static org.assertj.core.api.Assertions.assertThat;

/** GAZE-COMPAT invariants 2 and 4. */
class GazeDispatcherTest {

    private static final long MS = 1_000_000;

    /** Axis-aligned rectangle target whose active flag can be switched. */
    private static final class Box implements GazeTarget {
        private final double x;
        private final double y;
        private final double w;
        private final double h;
        private boolean active = true;

        Box(double x, double y, double w, double h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        @Override
        public boolean isActive() {
            return active;
        }

        @Override
        public boolean contains(double sx, double sy) {
            return sx >= x && sx < x + w && sy >= y && sy < y + h;
        }
    }

    private final GazeDispatcher dispatcher = new GazeDispatcher(Duration.ofMillis(300));
    private final List<GazeEventType> events = new ArrayList<>();
    private final Box box = new Box(100, 100, 50, 50);

    private static GazeSample at(double x, double y, long ms) {
        return GazeSample.at(x, y, ms * MS, "test");
    }

    @Test
    void entersMovesAndExits() {
        dispatcher.register(box, (type, sample) -> events.add(type));

        dispatcher.dispatch(at(10, 10, 0));
        dispatcher.dispatch(at(120, 120, 10));
        dispatcher.dispatch(at(121, 121, 20));
        dispatcher.dispatch(at(300, 300, 30));

        assertThat(events).containsExactly(ENTERED, MOVED, EXITED);
    }

    @Test
    void inactiveTargetReceivesNothingAndExitsWhenDisabledWhileGazed() {
        dispatcher.register(box, (type, sample) -> events.add(type));
        box.active = false;
        dispatcher.dispatch(at(120, 120, 0));
        assertThat(events).isEmpty();

        box.active = true;
        dispatcher.dispatch(at(120, 120, 10));
        box.active = false;
        dispatcher.dispatch(at(120, 120, 20));

        assertThat(events).containsExactly(ENTERED, EXITED);
    }

    @Test
    void unregisteringAGazedTargetSendsExitedOnce() {
        GazeDispatcher.Registration registration = dispatcher.register(box, (type, sample) -> events.add(type));
        dispatcher.dispatch(at(120, 120, 0));

        registration.close();
        registration.close();

        assertThat(events).containsExactly(ENTERED, EXITED);
        assertThat(dispatcher.registeredCount()).isZero();
    }

    @Test
    void listenerMayUnregisterAnotherTargetDuringDispatch() {
        Box other = new Box(100, 100, 50, 50);
        List<String> received = new ArrayList<>();
        GazeDispatcher.Registration[] otherRegistration = new GazeDispatcher.Registration[1];
        dispatcher.register(box, (type, sample) -> {
            received.add("box " + type);
            otherRegistration[0].close();
        });
        otherRegistration[0] = dispatcher.register(other, (type, sample) -> received.add("other " + type));

        dispatcher.dispatch(at(120, 120, 0));

        assertThat(received).containsExactly("box ENTERED");
    }

    @Test
    void blinksAreIgnoredButALongLossOfGazeExitsTargets() {
        dispatcher.register(box, (type, sample) -> events.add(type));
        dispatcher.dispatch(at(120, 120, 0));

        dispatcher.dispatch(GazeSample.invalid(200 * MS, "test"));
        assertThat(events).containsExactly(ENTERED);

        dispatcher.dispatch(GazeSample.invalid(301 * MS, "test"));
        assertThat(events).containsExactly(ENTERED, EXITED);

        dispatcher.dispatch(at(120, 120, 400));
        assertThat(events).containsExactly(ENTERED, EXITED, ENTERED);
    }

    /** v1 never re-armed a button re-enabled under the gaze: the gaze must leave and come back. */
    @Test
    void targetReenabledUnderTheGazeIsNotReenteredUntilTheGazeLeaves() {
        dispatcher.register(box, (type, sample) -> events.add(type));
        dispatcher.dispatch(at(120, 120, 0));
        box.active = false;
        dispatcher.dispatch(at(121, 121, 10));
        box.active = true;
        dispatcher.dispatch(at(122, 122, 20));
        dispatcher.dispatch(at(123, 123, 30));
        assertThat(events).containsExactly(ENTERED, EXITED);

        dispatcher.dispatch(at(300, 300, 40));
        dispatcher.dispatch(at(120, 120, 50));
        assertThat(events).containsExactly(ENTERED, EXITED, ENTERED);
    }

    @Test
    void targetEnabledUnderTheGazeWithoutPriorVisitIsEntered() {
        box.active = false;
        dispatcher.register(box, (type, sample) -> events.add(type));
        dispatcher.dispatch(at(120, 120, 0));
        box.active = true;
        dispatcher.dispatch(at(121, 121, 10));

        assertThat(events).containsExactly(ENTERED);
    }

    @Test
    void exitsAreSentBeforeEntersWithinOneSample() {
        Box right = new Box(150, 100, 50, 50);
        List<String> received = new ArrayList<>();
        dispatcher.register(right, (type, sample) -> received.add("right " + type));
        dispatcher.register(box, (type, sample) -> received.add("left " + type));
        dispatcher.dispatch(at(120, 120, 0));

        dispatcher.dispatch(at(160, 120, 10));

        assertThat(received).containsExactly("left ENTERED", "left EXITED", "right ENTERED");
    }

    @Test
    void overlappingTargetsAreAllNotified() {
        Box big = new Box(0, 0, 1000, 1000);
        List<String> received = new ArrayList<>();
        dispatcher.register(box, (type, sample) -> received.add("box " + type));
        dispatcher.register(big, (type, sample) -> received.add("big " + type));

        dispatcher.dispatch(at(120, 120, 0));

        assertThat(received).containsExactly("box ENTERED", "big ENTERED");
    }
}
