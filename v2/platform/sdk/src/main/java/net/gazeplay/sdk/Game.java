package net.gazeplay.sdk;

/**
 * A game. Implementations are {@code public final}, have a public no-argument constructor and are
 * annotated with {@link GazePlayGame}. One instance is created per play session.
 *
 * @param <V> variant enum, {@link NoVariant} when the game has none
 */
public interface Game<V extends Enum<V>> {

    /**
     * Builds the game in {@link GameContext#root()} and starts it. Called on the JavaFX application thread.
     * Everything created here that outlives this call (animations, listeners, gaze registrations, timers)
     * must be registered in {@link GameContext#scope()} so that leaving the game releases it.
     */
    void start(GameContext context, V variant);
}
