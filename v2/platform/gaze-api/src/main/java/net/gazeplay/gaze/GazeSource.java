package net.gazeplay.gaze;

/**
 * A device or emulation producing gaze samples (mouse, Tobii, EyeTribe...).
 * <p>
 * Contract, verified for every implementation by the source contract test suite:
 * <ul>
 *   <li>{@link #start(GazeSink)} and {@link #stop()} are idempotent and never throw because a device
 *       is missing: the source reports {@link GazeSourceStatus#UNAVAILABLE} instead;</li>
 *   <li>samples carry monotonic, non-decreasing timestamps;</li>
 *   <li>after {@link #stop()} returns, the sink receives no more samples.</li>
 * </ul>
 */
public interface GazeSource extends AutoCloseable {

    /** Stable identifier, also used in configuration ({@code mouse_control}, {@code tobii}, {@code eyetribe}). */
    String id();

    /** Starts producing samples into {@code sink}. Calling it again while running has no effect. */
    void start(GazeSink sink);

    /** Stops producing samples and releases device resources. */
    void stop();

    GazeSourceStatus status();

    @Override
    default void close() {
        stop();
    }
}
