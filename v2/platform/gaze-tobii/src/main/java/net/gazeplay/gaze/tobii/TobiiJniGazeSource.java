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
 *   <li>a position frozen for {@link #FROZEN_THRESHOLD} (the bridge's silent failure mode) is reported as
 *       {@link GazeSourceStatus#UNAVAILABLE} and its samples are marked invalid, so that no fixation can
 *       complete on the screen centre without a gaze (GAZE-COMPAT invariants 5 and 6);</li>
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
        GazeSample sample;
        try {
            float[] ratios = bridge.gazePosition();
            sample = screen.get().sampleFromRatios(ratios[0], ratios[1], now, ID);
        } catch (RuntimeException | LinkageError e) {
            if (!failureLogged) {
                log.warn("Tobii eye tracker unavailable", e);
                failureLogged = true;
            }
            status = GazeSourceStatus.UNAVAILABLE;
            sink.accept(GazeSample.invalid(now, ID));
            return;
        }
        if (frozenDetector.update(sample)) {
            if (status != GazeSourceStatus.UNAVAILABLE) {
                log.warn("Tobii eye tracker reports a frozen position: tracker missing or not initialised");
            }
            status = GazeSourceStatus.UNAVAILABLE;
            sink.accept(GazeSample.invalid(now, ID));
            return;
        }
        status = GazeSourceStatus.RUNNING;
        sink.accept(sample);
    }

    @Override
    public synchronized void stop() {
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
