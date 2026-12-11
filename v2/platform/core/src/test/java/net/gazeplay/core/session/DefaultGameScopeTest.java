package net.gazeplay.core.session;

import javafx.beans.property.SimpleIntegerProperty;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Scope behaviour that needs no JavaFX toolkit (properties only). */
class DefaultGameScopeTest {

    @Test
    void releasesInReverseOrderAndIsolatesFailures() {
        List<String> order = new ArrayList<>();
        DefaultGameScope scope = new DefaultGameScope();
        scope.onClose(() -> order.add("first"));
        scope.onClose(() -> {
            throw new IllegalStateException("boom");
        });
        scope.onClose(() -> order.add("last"));

        scope.close();

        assertThat(order).containsExactly("last", "first");
        assertThat(scope.size()).isZero();
        assertThat(scope.isClosed()).isTrue();
    }

    @Test
    void listenersAreRemovedOnClose() {
        SimpleIntegerProperty property = new SimpleIntegerProperty();
        List<Integer> seen = new ArrayList<>();
        DefaultGameScope scope = new DefaultGameScope();
        scope.listen(property, (observable, oldValue, newValue) -> seen.add(newValue.intValue()));

        property.set(1);
        scope.close();
        property.set(2);

        assertThat(seen).containsExactly(1);
    }

    /** Frames driven by hand: what an AnimationTimer would do, without the JavaFX toolkit. */
    private static final class FakeTicker implements ScopedFrameLoop.Ticker {
        final java.util.function.LongConsumer handler;
        boolean started;

        FakeTicker(java.util.function.LongConsumer handler) {
            this.handler = handler;
        }

        @Override
        public void start() {
            started = true;
        }

        @Override
        public void stop() {
            started = false;
        }

        void frame(long now) {
            if (started) {
                handler.accept(now);
            }
        }
    }

    @Test
    void aFrameLoopPausesResumesAndNeverRestartsAfterTheScopeCloses() {
        List<Long> frames = new ArrayList<>();
        FakeTicker[] ticker = new FakeTicker[1];
        DefaultGameScope scope = new DefaultGameScope();
        net.gazeplay.sdk.FrameLoop loop = scope.everyFrame(frames::add,
            handler -> ticker[0] = new FakeTicker(handler));

        assertThat(loop.isRunning()).isTrue();
        ticker[0].frame(1);
        loop.pause();
        ticker[0].frame(2);
        loop.resume();
        ticker[0].frame(3);
        scope.close();
        loop.resume();
        ticker[0].frame(4);

        assertThat(frames).containsExactly(1L, 3L);
        assertThat(loop.isRunning()).isFalse();
        assertThat(ticker[0].started).as("timer stopped for good").isFalse();
    }

    @Test
    void aFailingFrameIsReportedOnceAndStopsTheLoop() {
        int[] calls = {0};
        FakeTicker[] ticker = new FakeTicker[1];
        DefaultGameScope scope = new DefaultGameScope();
        net.gazeplay.sdk.FrameLoop loop = scope.everyFrame(now -> {
            calls[0]++;
            throw new IllegalStateException("broken game");
        }, handler -> ticker[0] = new FakeTicker(handler));

        ticker[0].frame(1);
        ticker[0].frame(2);
        loop.resume();
        ticker[0].frame(3);

        assertThat(calls[0]).isEqualTo(1);
        assertThat(loop.isRunning()).isFalse();
        scope.close();
    }

    @Test
    void nothingCanBeAttachedToAClosedScope() {
        SimpleIntegerProperty property = new SimpleIntegerProperty();
        DefaultGameScope scope = new DefaultGameScope();
        scope.close();

        assertThatThrownBy(() -> scope.listen(property, (o, a, b) -> { })).isInstanceOf(IllegalStateException.class);
        property.set(3); // the listener was not attached: no exception, nothing to release
        assertThat(scope.size()).isZero();
    }
}
