package net.gazeplay.gaze.tobii;

/** Access to a Tobii Stream Engine binding. Separated so that tests can use a fake device. */
@FunctionalInterface
public interface TobiiBridge {

    /**
     * Returns the latest gaze position as screen ratios {@code [x, y]} in 0..1.
     *
     * @throws RuntimeException or {@link LinkageError} when the native library cannot be used
     */
    float[] gazePosition();
}
