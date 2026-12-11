package net.gazeplay.gaze.tobii;

import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSink;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.gaze.ScreenGeometry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Tobii source calling Stream Engine directly through the Foreign Function and Memory API (ADR-0003),
 * without the JNI library of v1. Optional ({@code --tobii-backend ffm}): {@link TobiiJniGazeSource} stays
 * the default until this backend is validated on real hardware (GAZE-COMPAT §4 ter).
 * <p>
 * Same samples as the JNI source: Tobii ratios converted with the geometry of the screen showing GazePlay,
 * read at every sample, and the same {@link #ID}. Differences, all coming from the direct use of the API:
 * <ul>
 *   <li>Tobii's own validity flag is used: a gaze point marked invalid gives an invalid sample (no
 *       frozen-position guess, no {@code (0.5, 0.5)} when the tracker is missing);</li>
 *   <li>every gaze point is delivered (the tracker's rate, 33 to 90 Hz), instead of the latest one every
 *       10 ms; the device is read every {@link #POLL_PERIOD};</li>
 *   <li>a missing tracker gives {@link GazeSourceStatus#UNAVAILABLE}; the source looks for it again every
 *       {@link #DEFAULT_RETRY_PERIOD} and reconnects after an unplug (the JNI library never recovers);</li>
 *   <li>when no gaze point arrives for {@link #STALE_AFTER} (tracker missing or silent), an invalid sample is
 *       sent at that period, so that the dispatcher ends any fixation after its grace period;</li>
 *   <li>{@link #stop()} closes the connection and frees every native resource; the library itself stays
 *       loaded until the JVM exits.</li>
 * </ul>
 * One daemon thread reads the tracker: it loads the library (extraction and SHA-256 check, never on the
 * caller's thread), makes every Stream Engine call and receives the callbacks. A failure never escapes:
 * the source reports {@link GazeSourceStatus#UNAVAILABLE}.
 */
public final class TobiiFfmGazeSource implements GazeSource {

    /** Same configuration value and sample source as the JNI backend ({@code EYE_TRACKER=tobii}). */
    public static final String ID = TobiiJniGazeSource.ID;
    static final Duration POLL_PERIOD = Duration.ofMillis(5);
    static final Duration STALE_AFTER = Duration.ofMillis(100);
    /** Failed reconnections before the API is created again and the devices enumerated (a replaced tracker). */
    static final int MAX_RECONNECTS = 5;
    /**
     * Connected but silent for this many retry periods (10 s by default): reported {@link GazeSourceStatus#UNAVAILABLE}
     * so that the user is warned, in case a driver reports no error when the tracker is unplugged.
     */
    static final int SILENT_RETRY_PERIODS = 5;
    /** Shortest silence reported as unavailable (a user simply looking away for a moment is not a failure). */
    static final Duration MIN_SILENCE = Duration.ofSeconds(1);
    static final Duration DEFAULT_RETRY_PERIOD = Duration.ofSeconds(2);
    private static final Duration STOP_TIMEOUT = Duration.ofSeconds(2);

    private static final Logger log = LoggerFactory.getLogger(TobiiFfmGazeSource.class);

    /** Loads the Stream Engine binding; called on the reader thread. */
    @FunctionalInterface
    interface EngineLoader {
        StreamEngine load() throws StreamEngineException;
    }

    private final EngineLoader loader;
    private final Supplier<ScreenGeometry> screen;
    private final LongSupplier clock;
    private final boolean platformSupported;
    private final Duration retryPeriod;

    private final Object engineLock = new Object();
    private StreamEngine engine; // guarded by engineLock, loaded once per source
    private Run run;
    private ExecutorService reader;
    private volatile GazeSourceStatus status = GazeSourceStatus.STOPPED;

    /** Source for the current platform; the library is extracted under {@code user.home} (see {@link StreamEngineLibrary}). */
    public TobiiFfmGazeSource(Supplier<ScreenGeometry> screen) {
        this(defaultLoader(System.getProperty("os.name", ""), System.getProperty("os.arch", ""),
                Path.of(System.getProperty("user.home"))),
            screen, System::nanoTime,
            TobiiJniGazeSource.isSupported(System.getProperty("os.name", ""), System.getProperty("os.arch", "")),
            DEFAULT_RETRY_PERIOD);
    }

    TobiiFfmGazeSource(EngineLoader loader, Supplier<ScreenGeometry> screen, LongSupplier clock,
                       boolean platformSupported, Duration retryPeriod) {
        this.loader = Objects.requireNonNull(loader, "loader");
        this.screen = Objects.requireNonNull(screen, "screen");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.platformSupported = platformSupported;
        this.retryPeriod = Objects.requireNonNull(retryPeriod, "retryPeriod");
    }

    /** Extracts the binary of this platform to the GazePlay v2 folder of {@code userHome}, then loads it. */
    static EngineLoader defaultLoader(String osName, String osArch, Path userHome) {
        return () -> {
            StreamEngineLibrary library = StreamEngineLibrary.forPlatform(osName, osArch).orElseThrow(
                () -> new StreamEngineException("No Tobii Stream Engine for " + osName + " " + osArch, -1));
            Path file = library.extract(StreamEngineLibrary.defaultDirectory(osName, userHome), userHome,
                TobiiFfmGazeSource.class.getClassLoader());
            return FfmStreamEngine.load(file);
        };
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public synchronized void start(GazeSink sink) {
        Objects.requireNonNull(sink, "sink");
        if (run != null) {
            return;
        }
        if (!platformSupported) {
            log.warn("Tobii eye trackers are not supported on {} {}", System.getProperty("os.name"),
                System.getProperty("os.arch"));
            status = GazeSourceStatus.UNAVAILABLE;
            return;
        }
        Run current = new Run(sink);
        run = current;
        status = GazeSourceStatus.RUNNING;
        reader = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "gazeplay-tobii-ffm");
            thread.setDaemon(true);
            return thread;
        });
        reader.execute(() -> readSafely(current));
        reader.shutdown(); // the thread ends with the read loop
    }

    /**
     * Stops reading. Returns once the connection is closed and the native resources are freed, or after
     * 2 s if a Stream Engine call hangs (the reader thread then frees them when
     * the call returns). No sample is delivered after it returns in any case. Never call it on the JavaFX
     * application thread.
     */
    @Override
    public synchronized void stop() {
        Run current = run;
        ExecutorService executor = reader;
        run = null;
        reader = null;
        if (current != null) {
            current.stop();
        }
        if (executor != null) {
            try {
                if (!executor.awaitTermination(STOP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) {
                    log.warn("Tobii reader did not stop within {} s", STOP_TIMEOUT.toSeconds());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        status = GazeSourceStatus.STOPPED;
    }

    @Override
    public GazeSourceStatus status() {
        return status;
    }

    /** Not guarded by {@code this}: {@link #stop()} holds it while waiting for the reader thread. */
    private StreamEngine engine() throws StreamEngineException {
        synchronized (engineLock) {
            if (engine == null) {
                engine = loader.load();
                log.info("Tobii Stream Engine {} loaded (FFM backend)", engine.version());
            }
            return engine;
        }
    }

    /** Nothing may escape the reader thread: any failure is a missing tracker. */
    private void readSafely(Run current) {
        try {
            read(current);
        } catch (RuntimeException | LinkageError e) {
            log.error("Unexpected error while reading the Tobii eye tracker", e);
            current.setStatus(GazeSourceStatus.UNAVAILABLE);
        }
    }

    private void read(Run current) {
        StreamEngine loaded;
        try {
            loaded = engine();
        } catch (StreamEngineException | RuntimeException | LinkageError e) {
            log.warn("Tobii Stream Engine cannot be loaded: Tobii eye trackers are unavailable", e);
            while (!current.stopped) {
                current.unavailable(STALE_AFTER);
            }
            return;
        }
        while (!current.stopped) {
            try (StreamEngine.Api api = loaded.createApi()) {
                readDevices(current, api);
            } catch (StreamEngineException e) {
                current.warnOnce("Tobii eye tracker unavailable: " + e.getMessage());
            }
            current.unavailable(retryPeriod);
        }
    }

    /** Returns when the API must be created again (or the source is stopped). */
    private void readDevices(Run current, StreamEngine.Api api) throws StreamEngineException {
        while (!current.stopped) {
            List<String> urls = api.localDeviceUrls();
            if (urls.isEmpty()) {
                current.warnOnce("No Tobii eye tracker connected");
                current.unavailable(retryPeriod);
                continue;
            }
            try (StreamEngine.Device device = api.connect(urls.get(0), current::onGazePoint)) {
                log.info("Tobii eye tracker connected: {}", urls.get(0));
                current.connected();
                readDevice(current, device);
            }
        }
    }

    /** Returns when the device must be created again (or the source is stopped). */
    private void readDevice(Run current, StreamEngine.Device device) throws StreamEngineException {
        while (!current.stopped) {
            int error = device.processCallbacks();
            if (error == StreamEngine.ERROR_CONNECTION_FAILED || error == StreamEngine.ERROR_CONNECTION_FAILED_DRIVER) {
                log.warn("Tobii eye tracker disconnected (error {}): reconnecting", error);
                int attempts = 0;
                while (!current.stopped) {
                    current.unavailable(retryPeriod);
                    if (!current.stopped && device.reconnect() == StreamEngine.NO_ERROR) {
                        log.info("Tobii eye tracker reconnected");
                        current.connected();
                        break;
                    }
                    if (++attempts >= MAX_RECONNECTS) {
                        // Maybe another tracker now (another URL): start over with a new API and enumeration.
                        throw new StreamEngineException("tobii_device_reconnect failed " + attempts + " times", error);
                    }
                }
            } else if (error != StreamEngine.NO_ERROR && error != StreamEngine.ERROR_TIMED_OUT) {
                throw new StreamEngineException("tobii_device_process_callbacks failed", error);
            } else {
                current.sendInvalidIfStale();
                current.pause(POLL_PERIOD);
            }
        }
    }

    /** One start/stop cycle. Only its reader thread sends samples; {@link #stop()} may run on any thread. */
    private final class Run {

        private final GazeSink sink;
        private final CountDownLatch stopSignal = new CountDownLatch(1);
        private volatile boolean stopped;
        private long lastSentNanos;
        private long lastPointNanos;
        private boolean warned;

        Run(GazeSink sink) {
            this.sink = sink;
            this.lastSentNanos = clock.getAsLong();
            this.lastPointNanos = lastSentNanos;
        }

        /** Gaze point callback, on the reader thread (inside {@code tobii_device_process_callbacks}). */
        void onGazePoint(boolean valid, float x, float y) {
            long now = clock.getAsLong();
            lastPointNanos = now;
            GazeSample sample = GazeSample.invalid(now, ID);
            if (valid) {
                try {
                    sample = screen.get().sampleFromRatios(x, y, now, ID);
                } catch (RuntimeException e) { // non-finite ratios, or no screen geometry yet
                    log.debug("Tobii gaze point ignored: {}, {}", x, y, e);
                }
            }
            send(GazeSourceStatus.RUNNING, sample);
        }

        void connected() {
            warned = false;
            lastSentNanos = clock.getAsLong();
            lastPointNanos = lastSentNanos;
            setStatus(GazeSourceStatus.RUNNING);
        }

        void sendInvalidIfStale() {
            long now = clock.getAsLong();
            if (now - lastSentNanos >= STALE_AFTER.toNanos()) {
                // Connected but no point: the user looks away, or a silent driver (no point for long: warned).
                long silentAfter = Math.max(retryPeriod.toNanos() * SILENT_RETRY_PERIODS, MIN_SILENCE.toNanos());
                boolean silent = now - lastPointNanos >= silentAfter;
                send(silent ? GazeSourceStatus.UNAVAILABLE : GazeSourceStatus.RUNNING, GazeSample.invalid(now, ID));
            }
        }

        /** Reports a missing tracker for {@code duration}: invalid samples every {@link #STALE_AFTER}. */
        void unavailable(Duration duration) {
            long end = System.nanoTime() + duration.toNanos();
            do {
                send(GazeSourceStatus.UNAVAILABLE, GazeSample.invalid(clock.getAsLong(), ID));
                pause(STALE_AFTER.compareTo(duration) < 0 ? STALE_AFTER : duration);
            } while (!stopped && System.nanoTime() < end);
        }

        void warnOnce(String message) {
            if (!warned) {
                warned = true;
                log.warn(message);
            }
        }

        void pause(Duration duration) {
            try {
                stopSignal.await(duration.toNanos(), TimeUnit.NANOSECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                stop();
            }
        }

        private void send(GazeSourceStatus newStatus, GazeSample sample) {
            synchronized (this) {
                if (stopped) {
                    return; // stop() has returned or is returning: never deliver anything after it
                }
                status = newStatus;
                lastSentNanos = sample.timestampNanos();
                sink.accept(sample);
            }
        }

        void setStatus(GazeSourceStatus newStatus) {
            synchronized (this) {
                if (!stopped) {
                    status = newStatus;
                }
            }
        }

        void stop() {
            synchronized (this) {
                stopped = true;
            }
            stopSignal.countDown();
        }
    }
}
