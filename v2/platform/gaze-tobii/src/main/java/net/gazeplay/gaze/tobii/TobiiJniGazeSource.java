package net.gazeplay.gaze.tobii;

import net.gazeplay.gaze.FrozenTrackerDetector;
import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSink;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.gaze.ScreenGeometry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Tobii source using the legacy JNI bridge, with the same sampling as v1 (one poll every 10 ms).
 * <p>
 * Differences with v1, all on the safe side:
 * <ul>
 *   <li>the position is converted with the geometry of the screen showing GazePlay, read at every
 *       sample (multi-screen, GAZE-COMPAT invariant 1);</li>
 *   <li>a bridge failure never escapes: the source reports {@link GazeSourceStatus#UNAVAILABLE};</li>
 *   <li>the exact ratios {@code (0.5, 0.5)} are the bridge's initial value, returned forever when no tracker
 *       is connected (verified in the native code): such samples are invalid immediately and the source is
 *       {@link GazeSourceStatus#UNAVAILABLE}, so that no fixation can start on the screen centre without a
 *       tracker (GAZE-COMPAT invariants 5 and 6);</li>
 *   <li>any other position frozen bit-for-bit for {@link #FROZEN_THRESHOLD} means the gaze is lost (eyes
 *       closed, user away): samples become invalid but the status stays {@link GazeSourceStatus#RUNNING},
 *       because the tracker itself works;</li>
 *   <li>samples go to a sink instead of one {@code Platform.runLater} per sample.</li>
 * </ul>
 */
public final class TobiiJniGazeSource implements GazeSource {

    /** Configuration value used by v1 ({@code EYE_TRACKER=tobii}). */
    public static final String ID = "tobii";
    static final Duration POLL_PERIOD = Duration.ofMillis(10);
    static final Duration FROZEN_THRESHOLD = Duration.ofSeconds(2);

    private static final Logger log = LoggerFactory.getLogger(TobiiJniGazeSource.class);

    private final TobiiBridge bridge;
    private final Supplier<ScreenGeometry> screen;
    private final LongSupplier clock;
    private final boolean platformSupported;

    private volatile boolean stopped = true;
    private ScheduledExecutorService poller;
    private ScheduledFuture<?> pollTask;
    private volatile GazeSourceStatus status = GazeSourceStatus.STOPPED;
    private FrozenTrackerDetector frozenDetector;
    private boolean failureLogged;

    /** Source for the current platform, using the legacy JNI library. */
    public TobiiJniGazeSource(Supplier<ScreenGeometry> screen) {
        this(new LegacyJniTobiiBridge(), screen, System::nanoTime, isSupported(System.getProperty("os.name", ""),
            System.getProperty("os.arch", "")));
    }

    TobiiJniGazeSource(TobiiBridge bridge, Supplier<ScreenGeometry> screen, LongSupplier clock,
                       boolean platformSupported) {
        this.bridge = Objects.requireNonNull(bridge, "bridge");
        this.screen = Objects.requireNonNull(screen, "screen");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.platformSupported = platformSupported;
    }

    /** The Tobii natives shipped with the JNI bridge exist for Windows x64 and Linux x64 only. */
    static boolean isSupported(String osName, String osArch) {
        String os = osName.toLowerCase(Locale.ROOT);
        String arch = osArch.toLowerCase(Locale.ROOT);
        boolean x64 = arch.equals("amd64") || arch.equals("x86_64");
        return x64 && (os.startsWith("windows") || os.startsWith("linux"));
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public synchronized void start(GazeSink sink) {
        Objects.requireNonNull(sink, "sink");
        if (poller != null) {
            return;
        }
        if (!platformSupported) {
            log.warn("Tobii eye trackers are not supported on {} {}", System.getProperty("os.name"),
                System.getProperty("os.arch"));
            status = GazeSourceStatus.UNAVAILABLE;
            return;
        }
        frozenDetector = new FrozenTrackerDetector(FROZEN_THRESHOLD);
        failureLogged = false;
        ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, runnable -> {
            Thread thread = new Thread(runnable, "gazeplay-tobii-poller");
            thread.setDaemon(true);
            return thread;
        });
        executor.setRemoveOnCancelPolicy(true);
        poller = executor;
        stopped = false;
        status = GazeSourceStatus.RUNNING;
        pollTask = poller.scheduleAtFixedRate(() -> pollSafely(sink), 0, POLL_PERIOD.toNanos(), TimeUnit.NANOSECONDS);
    }

    /** A periodic task that throws is never run again: nothing may escape a poll. */
    private void pollSafely(GazeSink sink) {
        try {
            poll(sink);
        } catch (RuntimeException e) {
            log.error("Unexpected error while polling the Tobii eye tracker", e);
            status = GazeSourceStatus.UNAVAILABLE;
        }
    }

    // A native bridge may throw LinkageError (UnsatisfiedLinkError): caught on purpose.
    private void poll(GazeSink sink) {
        long now = clock.getAsLong();
        float[] ratios;
        GazeSample sample;
        try {
            ratios = bridge.gazePosition();
            sample = screen.get().sampleFromRatios(ratios[0], ratios[1], now, ID);
        } catch (RuntimeException | LinkageError e) {
            if (!failureLogged) {
                log.warn("Tobii eye tracker unavailable", e);
                failureLogged = true;
            }
            report(GazeSourceStatus.UNAVAILABLE, GazeSample.invalid(now, ID), sink);
            return;
        }
        if (isBridgeInitialValue(ratios)) {
            if (status != GazeSourceStatus.UNAVAILABLE) {
                log.warn("Tobii eye tracker sends no data: tracker missing or not initialised");
            }
            report(GazeSourceStatus.UNAVAILABLE, GazeSample.invalid(now, ID), sink);
            return;
        }
        // Frozen check on the raw ratios: a moving window or screen must not hide a frozen tracker.
        if (frozenDetector.update(GazeSample.at(ratios[0], ratios[1], now, ID))) {
            log.debug("Tobii position frozen: gaze lost");
            report(GazeSourceStatus.RUNNING, GazeSample.invalid(now, ID), sink);
            return;
        }
        report(GazeSourceStatus.RUNNING, sample, sink);
    }

    /** Value of the bridge's position before any data came from a tracker (native static initialiser). */
    static boolean isBridgeInitialValue(float[] ratios) {
        return Float.compare(ratios[0], 0.5f) == 0 && Float.compare(ratios[1], 0.5f) == 0;
    }

    private void report(GazeSourceStatus newStatus, GazeSample sample, GazeSink sink) {
        if (stopped) {
            return; // stop() has been called: never deliver anything after it
        }
        status = newStatus;
        sink.accept(sample);
    }

    /**
     * Stops polling. May block up to one second while the first native call completes: never call it on
     * the JavaFX application thread.
     */
    @Override
    public synchronized void stop() {
        stopped = true;
        ScheduledExecutorService executor = poller;
        poller = null;
        if (pollTask != null) {
            pollTask.cancel(false);
            pollTask = null;
        }
        if (executor != null) {
            executor.shutdownNow();
            try {
                // Guarantees that no sample is delivered after stop() returns.
                if (!executor.awaitTermination(1, TimeUnit.SECONDS)) {
                    log.warn("Tobii poller did not stop within 1 s");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        // Set last: a poll still running during shutdown may have updated the status.
        status = GazeSourceStatus.STOPPED;
    }

    @Override
    public GazeSourceStatus status() {
        return status;
    }
}
