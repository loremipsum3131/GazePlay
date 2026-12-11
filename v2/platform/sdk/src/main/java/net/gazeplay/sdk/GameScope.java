package net.gazeplay.sdk;

import javafx.animation.Animation;
import javafx.animation.AnimationTimer;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;

import java.time.Duration;
import java.util.function.LongConsumer;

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

    /**
     * Calls {@code frame} at every JavaFX frame (an {@link AnimationTimer}, as the v1 game loops) with the time of the
     * frame in nanoseconds ({@link AnimationTimer#handle(long)}, the {@link System#nanoTime()} base), until the scope
     * closes. Returns the loop, already running: {@link FrameLoop#pause()} and {@link FrameLoop#resume()} suspend
     * and resume it; once the scope has closed, {@code resume()} does nothing. If {@code frame} throws, the
     * exception is logged once and the loop stops for good.
     */
    FrameLoop everyFrame(LongConsumer frame);

    /** Runs {@code action} when the scope closes, after the resources registered later. */
    void onClose(Runnable action);
}
