package net.gazeplay.gaze;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Lock-free hand-over between a source thread and the UI thread that keeps only the most recent sample.
 * <p>
 * v1 posted one {@code Platform.runLater} per sample (100 Hz) and per registered node, flooding the JavaFX
 * thread. Here the source overwrites a single slot and the UI thread takes the latest sample once per frame.
 */
public final class LatestSampleBuffer implements GazeSink {

    private final AtomicReference<GazeSample> latest = new AtomicReference<>();

    @Override
    public void accept(GazeSample sample) {
        latest.set(sample);
    }

    /** Returns the most recent sample received since the previous call, if any. */
    public Optional<GazeSample> poll() {
        return Optional.ofNullable(latest.getAndSet(null));
    }
}
