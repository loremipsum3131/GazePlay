package net.gazeplay.core.stats;

import java.util.Objects;

/**
 * Records gaze and pointer positions of one game into a {@link GazeTrace}, sub-sampled to {@link #RATE_HZ}
 * per channel (ADR-0011): time is cut in slots of 1/30 s and only the first valid position of each slot is
 * kept, so a 60 Hz or 100 Hz tracker and an irregular pointer all give at most 30 points per second.
 * Positions outside the game area, not finite, or earlier than the start are ignored.
 */
public final class TraceRecorder {

    /** Recorded positions per second and per channel. */
    public static final int RATE_HZ = 30;

    private static final long SLOT_NANOS = 1_000_000_000L / RATE_HZ;

    private final long startNanos;
    private final GazeTrace trace;
    private final java.util.Map<GazeChannel, Long> lastSlot = new java.util.EnumMap<>(GazeChannel.class);

    /** Records from {@code startNanos}, the start of the game ({@link System#nanoTime()} time base). */
    public TraceRecorder(long startNanos) {
        this(startNanos, new GazeTrace());
    }

    TraceRecorder(long startNanos, GazeTrace trace) {
        this.startNanos = startNanos;
        this.trace = trace;
        for (GazeChannel channel : GazeChannel.values()) {
            lastSlot.put(channel, -1L);
        }
    }

    /**
     * Records a position if its slot of the channel is still free.
     *
     * @param nanos time of the sample ({@link System#nanoTime()} time base)
     * @param x     horizontal position in fraction of the game area width
     * @param y     vertical position in fraction of the game area height
     * @return whether the position was kept
     */
    public boolean accept(GazeChannel channel, long nanos, double x, double y) {
        Objects.requireNonNull(channel, "channel");
        long elapsed = nanos - startNanos;
        if (elapsed < 0 || !(x >= 0 && x <= 1 && y >= 0 && y <= 1)) {
            return false;
        }
        long slot = elapsed / SLOT_NANOS;
        if (slot <= lastSlot.get(channel)) {
            return false;
        }
        lastSlot.put(channel, slot);
        trace.add(elapsed / 1_000_000, x, y, channel);
        return true;
    }

    /**
     * Same as {@link #accept(GazeChannel, long, double, double)} with a time in milliseconds since the start
     * (v1 files); times beyond about 24 days are ignored.
     */
    public boolean acceptMillis(GazeChannel channel, long millis, double x, double y) {
        if (millis < 0 || millis > Integer.MAX_VALUE) {
            return false;
        }
        return accept(channel, startNanos + millis * 1_000_000, x, y);
    }

    public GazeTrace trace() {
        return trace;
    }
}
