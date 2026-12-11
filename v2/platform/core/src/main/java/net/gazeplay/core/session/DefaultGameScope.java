package net.gazeplay.core.session;

import javafx.animation.Animation;
import javafx.animation.PauseTransition;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import net.gazeplay.sdk.FrameLoop;
import net.gazeplay.sdk.GameScope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.LongConsumer;

/**
 * {@link GameScope} that releases everything in reverse order of registration. Each release is isolated:
 * one failing release never prevents the others. Must be used on the JavaFX thread.
 */
public final class DefaultGameScope implements GameScope, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(DefaultGameScope.class);

    private final Deque<Runnable> releases = new ArrayDeque<>();
    private boolean closed;

    @Override
    public <A extends Animation> A animate(A animation) {
        Objects.requireNonNull(animation, "animation");
        add(animation::stop);
        return animation;
    }

    @Override
    public <T> void listen(ObservableValue<T> observable, ChangeListener<? super T> listener) {
        ensureOpen(); // before attaching: a resource attached to a closed scope would have no owner
        observable.addListener(listener);
        add(() -> observable.removeListener(listener));
    }

    /** One-shot delay: released as soon as it has run, so that repeated delays do not pile up in the scope. */
    @Override
    public void after(Duration delay, Runnable action) {
        Objects.requireNonNull(action, "action");
        ensureOpen();
        PauseTransition pause = new PauseTransition(javafx.util.Duration.millis(delay.toNanos() / 1_000_000.0));
        Runnable release = pause::stop;
        add(release);
        pause.setOnFinished(event -> {
            releases.removeFirstOccurrence(release);
            action.run();
        });
        pause.play();
    }

    @Override
    public FrameLoop everyFrame(LongConsumer frame) {
        return everyFrame(frame, ScopedFrameLoop::animationTimer);
    }

    /** {@link #everyFrame(LongConsumer)} with another source of frames (tests). */
    FrameLoop everyFrame(LongConsumer frame, Function<LongConsumer, ScopedFrameLoop.Ticker> tickers) {
        Objects.requireNonNull(frame, "frame");
        ensureOpen();
        ScopedFrameLoop loop = new ScopedFrameLoop(frame, tickers);
        add(loop::finish);
        loop.resume();
        return loop;
    }

    @Override
    public void onClose(Runnable action) {
        add(Objects.requireNonNull(action, "action"));
    }

    /** Registers any resource release (used by the application for gaze registrations, media...). */
    public void add(Runnable release) {
        ensureOpen();
        releases.push(release);
    }

    /** Forgets a release that was already run by its owner (a registration closed by the game). */
    public void remove(Runnable release) {
        releases.removeFirstOccurrence(release);
    }

    /** Throws if the scope is closed; call it before creating a resource that will be registered. */
    public void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("The game scope is closed");
        }
    }

    /** Number of resources still registered (0 after {@link #close()}). */
    public int size() {
        return releases.size();
    }

    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        closed = true;
        while (!releases.isEmpty()) {
            try {
                releases.pop().run();
            } catch (RuntimeException e) {
                log.error("Error while releasing a game resource", e);
            }
        }
    }
}
