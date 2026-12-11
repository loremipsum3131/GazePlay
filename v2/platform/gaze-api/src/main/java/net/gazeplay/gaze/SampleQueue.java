package net.gazeplay.gaze;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;

/**
 * Hand-over of samples from a source thread to the UI thread, drained once per frame.
 * <p>
 * v1 posted one {@code Platform.runLater} per sample (100 Hz) and per registered node, flooding the JavaFX
 * thread. Here the source only enqueues, and the UI thread takes every sample received since the
 * previous frame in one call and dispatches them in order: no transition is lost, even for a saccade
 * crossing a small target between two frames. The queue is bounded; when the UI thread stalls, the
 * oldest samples are dropped.
 */
public final class SampleQueue implements GazeSink {

    /** About 2.5 s of samples at 100 Hz. */
    public static final int DEFAULT_CAPACITY = 256;

    private final ArrayBlockingQueue<GazeSample> queue;

    public SampleQueue() {
        this(DEFAULT_CAPACITY);
    }

    public SampleQueue(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be positive: " + capacity);
        }
        this.queue = new ArrayBlockingQueue<>(capacity);
    }

    @Override
    public void accept(GazeSample sample) {
        while (!queue.offer(sample)) {
            queue.poll(); // full: drop the oldest sample
        }
    }

    /** Returns, in arrival order, every sample received since the previous call. */
    public List<GazeSample> drain() {
        List<GazeSample> samples = new ArrayList<>(queue.size());
        queue.drainTo(samples);
        return samples;
    }
}
