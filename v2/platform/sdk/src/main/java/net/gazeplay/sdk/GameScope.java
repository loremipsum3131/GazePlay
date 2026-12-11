package net.gazeplay.sdk;

import javafx.animation.Animation;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;

import java.time.Duration;

/**
 * Owns everything a game creates. When the game ends, the scope stops and releases its content in
 * reverse order of registration, so that nothing of the game survives it (v1 leaked listeners,
 * timers and media players: AUDIT §4).
 */
public interface GameScope {

    /**
     * Registers an animation (stopped when the scope closes) and returns it, so calls can be chained.
     * Register long-lived animations once and reuse them (change their key frames, {@code playFromStart()}):
     * registering a new animation at every move keeps them all until the game ends.
     */
    <A extends Animation> A animate(A animation);

    /** Adds a listener that is removed when the scope closes. */
    <T> void listen(ObservableValue<T> observable, ChangeListener<? super T> listener);

    /** Runs {@code action} once after {@code delay} on the JavaFX thread, unless the scope closes first. */
    void after(Duration delay, Runnable action);

    /** Runs {@code action} when the scope closes, after the resources registered later. */
    void onClose(Runnable action);
}
