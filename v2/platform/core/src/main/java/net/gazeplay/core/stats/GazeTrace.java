package net.gazeplay.core.stats;

import java.util.Arrays;
import java.util.Objects;

/**
 * Positions recorded during a game, in compact form (13 bytes per point): time in milliseconds since the
 * start of the game, position in fraction of the game area (0 to 1), channel.
 * <p>
 * Bounded: beyond {@link #MAX_POINTS} points (more than 4 hours of both channels at 30 Hz) further points are
 * dropped and {@link #truncated()} is set, so that a game left running cannot exhaust memory.
 * Not thread-safe: filled on the JavaFX thread, then handed over to the writer thread once complete.
 */
public final class GazeTrace {

    /** Maximum number of points kept. */
    public static final int MAX_POINTS = 1_000_000;

    private static final byte GAZE_CODE = 0;
    private static final byte MOUSE_CODE = 1;
    private static final int INDEX_BITS = 20;

    private final int maxPoints;
    private int[] times = new int[256];
    private float[] xs = new float[256];
    private float[] ys = new float[256];
    private byte[] channels = new byte[256];
    private int size;
    private boolean truncated;
    private boolean recorded = true;

    public GazeTrace() {
        this(MAX_POINTS);
    }

    GazeTrace(int maxPoints) {
        if (maxPoints < 1 || maxPoints > MAX_POINTS) {
            throw new IllegalArgumentException("maxPoints out of range: " + maxPoints);
        }
        this.maxPoints = maxPoints;
    }

    /**
     * Adds a point; ignored (and {@link #truncated()} set) once the trace is full.
     *
     * @param millis time since the start of the game (capped at about 24 days)
     */
    public void add(long millis, double x, double y, GazeChannel channel) {
        Objects.requireNonNull(channel, "channel");
        if (!recorded) {
            throw new IllegalStateException("Positions of this game are not recorded");
        }
        if (size == maxPoints) {
            truncated = true;
            return;
        }
        if (size == times.length) {
            int capacity = (int) Math.min((long) size * 2, maxPoints);
            times = Arrays.copyOf(times, capacity);
            xs = Arrays.copyOf(xs, capacity);
            ys = Arrays.copyOf(ys, capacity);
            channels = Arrays.copyOf(channels, capacity);
        }
        times[size] = Math.clamp(millis, 0, Integer.MAX_VALUE);
        xs[size] = (float) x;
        ys[size] = (float) y;
        channels[size] = channel == GazeChannel.GAZE ? GAZE_CODE : MOUSE_CODE;
        size++;
    }

    /**
     * An empty trace of a game whose positions were not recorded ({@code STATS_RECORDING=summary}, ADR-0012):
     * written without {@code points}, and shown as "no trace recorded".
     */
    public static GazeTrace notRecorded() {
        GazeTrace trace = new GazeTrace(1);
        trace.markNotRecorded();
        return trace;
    }

    /** Marks the positions as not recorded (read from a file without positions). */
    void markNotRecorded() {
        recorded = false;
    }

    /** Whether the positions were recorded (false: a summary-only game, see {@link #notRecorded()}). */
    public boolean recorded() {
        return recorded;
    }

    /** Marks the trace as incomplete (read from a file that says so). */
    void markTruncated() {
        truncated = true;
    }

    /**
     * Orders the points by time, keeping the arrival order of equal times (the two channels arrive
     * interleaved, one frame apart at most).
     */
    public void sortByTime() {
        boolean sorted = true;
        for (int i = 1; i < size && sorted; i++) {
            sorted = times[i - 1] <= times[i];
        }
        if (sorted) {
            return;
        }
        // Time in the high bits, index in the low 20 bits (MAX_POINTS < 2^20): a stable primitive sort.
        long[] keys = new long[size];
        for (int i = 0; i < size; i++) {
            keys[i] = ((long) times[i] << INDEX_BITS) | i;
        }
        Arrays.sort(keys);
        int[] sortedTimes = new int[times.length];
        float[] sortedXs = new float[xs.length];
        float[] sortedYs = new float[ys.length];
        byte[] sortedChannels = new byte[channels.length];
        for (int i = 0; i < size; i++) {
            int from = (int) (keys[i] & ((1L << INDEX_BITS) - 1));
            sortedTimes[i] = times[from];
            sortedXs[i] = xs[from];
            sortedYs[i] = ys[from];
            sortedChannels[i] = channels[from];
        }
        times = sortedTimes;
        xs = sortedXs;
        ys = sortedYs;
        channels = sortedChannels;
    }

    public int size() {
        return size;
    }

    /** Whether points were dropped because the trace was full. */
    public boolean truncated() {
        return truncated;
    }

    /** Time of point {@code i}, in milliseconds since the start of the game. */
    public long time(int i) {
        Objects.checkIndex(i, size);
        return times[i];
    }

    public double x(int i) {
        Objects.checkIndex(i, size);
        return xs[i];
    }

    public double y(int i) {
        Objects.checkIndex(i, size);
        return ys[i];
    }

    public GazeChannel channel(int i) {
        Objects.checkIndex(i, size);
        return channels[i] == GAZE_CODE ? GazeChannel.GAZE : GazeChannel.MOUSE;
    }
}
