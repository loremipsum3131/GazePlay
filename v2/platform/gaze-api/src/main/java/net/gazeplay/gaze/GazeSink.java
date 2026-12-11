package net.gazeplay.gaze;

/**
 * Receives samples from a {@link GazeSource}. Implementations must be thread-safe and must return
 * quickly: sources call them from their own driver thread.
 */
@FunctionalInterface
public interface GazeSink {

    void accept(GazeSample sample);
}
