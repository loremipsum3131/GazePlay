package net.gazeplay.sdk;

/**
 * A frame loop of a game ({@link GameScope#everyFrame}): running when created, stopped for good when the scope
 * closes or when its callback throws. Must be used on the JavaFX thread.
 */
public interface FrameLoop {

    /** Stops calling the callback until {@link #resume()}. */
    void pause();

    /** Calls the callback again at every frame; does nothing once the scope is closed or the loop failed. */
    void resume();

    /** Whether the callback is called at every frame. */
    boolean isRunning();
}
