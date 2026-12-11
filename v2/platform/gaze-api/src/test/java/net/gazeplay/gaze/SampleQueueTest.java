package net.gazeplay.gaze;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class SampleQueueTest {

    @Test
    void drainsEverySampleInArrivalOrder() {
        SampleQueue queue = new SampleQueue();
        queue.accept(GazeSample.at(1, 1, 1, "mouse"));
        queue.accept(GazeSample.at(2, 2, 2, "mouse"));

        assertThat(queue.drain()).extracting(GazeSample::screenX).containsExactly(1.0, 2.0);
        assertThat(queue.drain()).isEmpty();
    }

    @Test
    void dropsTheOldestSamplesWhenFull() {
        SampleQueue queue = new SampleQueue(3);
        for (int i = 1; i <= 5; i++) {
            queue.accept(GazeSample.at(i, i, i, "tobii"));
        }

        assertThat(queue.drain()).extracting(GazeSample::screenX).containsExactly(3.0, 4.0, 5.0);
    }

    /** A saccade crossing a small target between two frames still produces ENTERED then EXITED. */
    @Test
    void aFastSaccadeAcrossASmallTargetIsNotLost() {
        SampleQueue queue = new SampleQueue();
        GazeDispatcher dispatcher = new GazeDispatcher();
        List<GazeEventType> events = new java.util.ArrayList<>();
        dispatcher.register(new GazeTarget() {
            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public boolean contains(double x, double y) {
                return x >= 100 && x < 110;
            }
        }, (type, sample) -> events.add(type));

        // Three samples (10 ms apart) arrive during one 16 ms frame; only the middle one is on the target.
        queue.accept(GazeSample.at(50, 0, 0, "tobii"));
        queue.accept(GazeSample.at(105, 0, 10_000_000, "tobii"));
        queue.accept(GazeSample.at(160, 0, 20_000_000, "tobii"));
        dispatcher.dispatchAll(queue.drain());

        assertThat(events).containsExactly(GazeEventType.ENTERED, GazeEventType.EXITED);
    }

    @Test
    void producerAndConsumerThreadsLoseNothingBelowCapacity() throws InterruptedException {
        SampleQueue queue = new SampleQueue(100_000);
        CountDownLatch done = new CountDownLatch(1);
        Thread producer = new Thread(() -> {
            for (int i = 1; i <= 50_000; i++) {
                queue.accept(GazeSample.at(i, i, i, "tobii"));
            }
            done.countDown();
        });
        producer.start();
        long received = 0;
        double last = 0;
        while (done.getCount() > 0 || received < 50_000) {
            for (GazeSample sample : queue.drain()) {
                assertThat(sample.screenX()).isGreaterThan(last);
                last = sample.screenX();
                received++;
            }
            if (done.await(1, TimeUnit.MILLISECONDS) && received >= 50_000) {
                break;
            }
        }
        assertThat(received).isEqualTo(50_000);
    }
}
