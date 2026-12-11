package net.gazeplay.gaze;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Contract every {@link GazeSource} must satisfy (see the {@link GazeSource} Javadoc and GAZE-COMPAT §3).
 * Implementations extend this class and provide a source that produces samples quickly, for example
 * backed by a fake device.
 */
public abstract class GazeSourceContract {

    private final List<GazeSample> received = new CopyOnWriteArrayList<>();
    private GazeSource source;

    /**
     * Creates a new, stopped source. A polling source must produce samples within a few milliseconds of
     * {@code start}; an event-driven source (mouse) produces them when {@link #produceInput} is called.
     */
    protected abstract GazeSource createSource();

    /** Simulates device input for event-driven sources; called repeatedly while waiting for samples. */
    protected void produceInput(GazeSource source) {
        // polling sources need no stimulation
    }

    private GazeSource source() {
        if (source == null) {
            source = createSource();
        }
        return source;
    }

    @AfterEach
    void stopSource() {
        if (source != null) {
            source.close();
        }
    }

    @Test
    void isStoppedBeforeStart() {
        assertThat(source().status()).isEqualTo(GazeSourceStatus.STOPPED);
        assertThat(source().id()).isNotBlank();
    }

    @Test
    void startAndStopAreIdempotentAndNeverThrow() {
        assertThatCode(() -> {
            source().start(received::add);
            source().start(received::add);
            source().stop();
            source().stop();
            source().close();
        }).doesNotThrowAnyException();
        assertThat(source().status()).isEqualTo(GazeSourceStatus.STOPPED);
    }

    @Test
    void producesSamplesWithNonDecreasingTimestamps() throws InterruptedException {
        source().start(received::add);
        waitForSamples(5);
        source().stop();

        assertThat(received).hasSizeGreaterThanOrEqualTo(5);
        for (int i = 1; i < received.size(); i++) {
            assertThat(received.get(i).timestampNanos()).isGreaterThanOrEqualTo(received.get(i - 1).timestampNanos());
        }
        assertThat(received).allSatisfy(sample -> assertThat(sample.sourceId()).isEqualTo(source().id()));
    }

    @Test
    void sendsNothingAfterStopReturns() throws InterruptedException {
        source().start(received::add);
        waitForSamples(1);
        source().stop();
        int countAtStop = received.size();

        for (int i = 0; i < 10; i++) {
            produceInput(source());
            TimeUnit.MILLISECONDS.sleep(10);
        }

        assertThat(received).hasSize(countAtStop);
    }

    private void waitForSamples(int count) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (received.size() < count && System.nanoTime() < deadline) {
            produceInput(source());
            TimeUnit.MILLISECONDS.sleep(5);
        }
    }
}
