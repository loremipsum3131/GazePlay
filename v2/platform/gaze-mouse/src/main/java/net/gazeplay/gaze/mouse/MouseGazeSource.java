package net.gazeplay.gaze.mouse;

import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSink;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceStatus;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Mouse pointer as a gaze source ({@code EYE_TRACKER=mouse_control}).
 * <p>
 * This is also how GazePlay works with software that drives the system cursor from the eyes (Tobii
 * Dynavox Computer Control, Windows Eye Control...). The UI layer forwards pointer moves to
 * {@link #pointerMoved(double, double)} in screen coordinates. Per GAZE-COMPAT §2 bis, this source never
 * emits invalid samples: a pointer leaving a target is always a real position, so exits are immediate,
 * like {@code MOUSE_EXITED} in v1.
 */
public final class MouseGazeSource implements GazeSource {

    /** Configuration value used by v1 ({@code EYE_TRACKER=mouse_control}). */
    public static final String ID = "mouse_control";

    private final LongSupplier clock;
    private volatile GazeSink sink;

    public MouseGazeSource() {
        this(System::nanoTime);
    }

    MouseGazeSource(LongSupplier clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void start(GazeSink sink) {
        Objects.requireNonNull(sink, "sink");
        if (this.sink == null) {
            this.sink = sink;
        }
    }

    /** Forwards a pointer position, in screen coordinates. Thread-safe; ignored while stopped. */
    public void pointerMoved(double screenX, double screenY) {
        GazeSink current = sink;
        if (current != null && Double.isFinite(screenX) && Double.isFinite(screenY)) {
            current.accept(GazeSample.at(screenX, screenY, clock.getAsLong(), ID));
        }
    }

    @Override
    public void stop() {
        sink = null;
    }

    @Override
    public GazeSourceStatus status() {
        return sink == null ? GazeSourceStatus.STOPPED : GazeSourceStatus.RUNNING;
    }
}
