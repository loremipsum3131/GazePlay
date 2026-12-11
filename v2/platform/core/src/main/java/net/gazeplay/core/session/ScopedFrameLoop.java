package net.gazeplay.core.session;

import javafx.animation.AnimationTimer;
import net.gazeplay.sdk.FrameLoop;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.LongConsumer;

/**
 * The {@link FrameLoop} of {@link DefaultGameScope#everyFrame}: an {@link AnimationTimer} that the game can pause
 * and resume, but never restart once the scope has closed it. A callback that throws is logged once and stops the
 * loop for good (an exception at every frame would flood the log 60 times a second). JavaFX thread only.
 */
final class ScopedFrameLoop implements FrameLoop {

    private static final Logger log = LoggerFactory.getLogger(ScopedFrameLoop.class);

    /** What calls {@link #onFrame} at every frame: an {@link AnimationTimer}, or a fake in tests. */
    interface Ticker {
        void start();

        void stop();
    }

    private final LongConsumer frame;
    private final Ticker ticker;
    private boolean running;
    private boolean finished;

    ScopedFrameLoop(LongConsumer frame, Function<LongConsumer, Ticker> tickers) {
        this.frame = Objects.requireNonNull(frame, "frame");
        this.ticker = tickers.apply(this::onFrame);
    }

    /** A {@link Ticker} driven by the JavaFX pulse. */
    static Ticker animationTimer(LongConsumer handler) {
        AnimationTimer timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                handler.accept(now);
            }
        };
        return new Ticker() {
            @Override
            public void start() {
                timer.start();
            }

            @Override
            public void stop() {
                timer.stop();
            }
        };
    }

    void onFrame(long now) {
        if (!running) {
            return;
        }
        try {
            frame.accept(now);
        } catch (RuntimeException e) {
            log.error("The frame loop of the game failed: stopped", e);
            finish();
        }
    }

    @Override
    public void pause() {
        if (running) {
            running = false;
            ticker.stop();
        }
    }

    @Override
    public void resume() {
        if (!finished && !running) {
            running = true;
            ticker.start();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /** Stops the loop for good (scope closed, or callback failed). */
    void finish() {
        finished = true;
        running = false;
        ticker.stop();
    }
}
