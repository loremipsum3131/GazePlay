package net.gazeplay.sdk;

/** Handle of a gaze registration; closing it stops the events. Closed automatically when the game ends. */
public interface GazeRegistration extends AutoCloseable {

    @Override
    void close();
}
