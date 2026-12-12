package net.gazeplay.core.session;

/**
 * The application's background music, as a game sees it: {@link net.gazeplay.sdk.Audio#pauseBackgroundMusic()}
 * pauses it until the game ends (v1 {@code BackgroundMusicManager.pause()} in soundsoflife and whereisit, which the
 * menu resumed). The v2 application plays no background music yet: {@link #NONE} until it does.
 */
@FunctionalInterface
public interface BackgroundMusic {

    /** No background music: pausing does nothing. */
    BackgroundMusic NONE = () -> () -> { };

    /** Pauses the music and returns what resumes it. JavaFX thread. */
    Runnable pause();
}
