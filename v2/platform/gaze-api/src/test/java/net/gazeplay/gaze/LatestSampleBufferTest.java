package net.gazeplay.gaze;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class LatestSampleBufferTest {

    @Test
    void keepsOnlyTheMostRecentSample() {
        LatestSampleBuffer buffer = new LatestSampleBuffer();
        buffer.accept(GazeSample.at(1, 1, 1, "mouse"));
        buffer.accept(GazeSample.at(2, 2, 2, "mouse"));

        assertThat(buffer.poll()).hasValueSatisfying(s -> assertThat(s.screenX()).isEqualTo(2));
        assertThat(buffer.poll()).isEmpty();
    }

    @Test
    void producerThreadAndConsumerThreadNeverLoseTheLastSample() throws InterruptedException {
        LatestSampleBuffer buffer = new LatestSampleBuffer();
        CountDownLatch done = new CountDownLatch(1);
        Thread producer = new Thread(() -> {
            for (int i = 1; i <= 100_000; i++) {
                buffer.accept(GazeSample.at(i, i, i, "tobii"));
            }
            done.countDown();
        });
        producer.start();
        double last = 0;
        while (done.getCount() > 0) {
            last = buffer.poll().map(GazeSample::screenX).orElse(last);
        }
        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        last = buffer.poll().map(GazeSample::screenX).orElse(last);

        assertThat(last).isEqualTo(100_000);
    }
}
