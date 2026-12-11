package net.gazeplay.gaze.tobii;

import net.gazeplay.gaze.DwellDetector;
import net.gazeplay.gaze.GazeDispatcher;
import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceContract;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.gaze.GazeTarget;
import net.gazeplay.gaze.SampleQueue;
import net.gazeplay.gaze.ScreenGeometry;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class TobiiFfmGazeSourceTest {

    private static final ScreenGeometry SECONDARY_SCREEN = new ScreenGeometry(1920, 0, 1280, 1024);
    private static final Duration FAST_RETRY = Duration.ofMillis(20);

    private final FakeStreamEngine engine = new FakeStreamEngine();
    private final List<GazeSample> samples = new CopyOnWriteArrayList<>();

    private TobiiFfmGazeSource source(StreamEngine streamEngine) {
        return new TobiiFfmGazeSource(() -> streamEngine, () -> SECONDARY_SCREEN, System::nanoTime, true, FAST_RETRY);
    }

    @Nested
    class Contract extends GazeSourceContract {
        @Override
        protected GazeSource createSource() {
            FakeStreamEngine moving = new FakeStreamEngine();
            moving.points = FakeStreamEngine.moving();
            return source(moving);
        }
    }

    @Test
    void convertsRatiosWithTheCurrentScreen() throws InterruptedException {
        engine.points = () -> new FakeStreamEngine.Point(true, 0.5f, 0.25f);
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> samples.stream().anyMatch(GazeSample::valid));

            assertThat(source.status()).isEqualTo(GazeSourceStatus.RUNNING);
        }

        GazeSample first = samples.stream().filter(GazeSample::valid).findFirst().orElseThrow();
        assertThat(first.screenX()).isEqualTo(1920 + 640);
        assertThat(first.screenY()).isEqualTo(256);
        assertThat(first.sourceId()).isEqualTo("tobii");
    }

    /** Unlike the JNI bridge, the centre of the screen is a valid position like any other. */
    @Test
    void theScreenCentreIsAValidGaze() throws InterruptedException {
        engine.points = () -> new FakeStreamEngine.Point(true, 0.5f, 0.5f);
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> samples.size() >= 5);
        }
        assertThat(samples).allSatisfy(sample -> {
            assertThat(sample.valid()).isTrue();
            assertThat(sample.screenX()).isEqualTo(1920 + 640);
        });
    }

    @Test
    void invalidGazePointsGiveInvalidSamples() throws InterruptedException {
        engine.points = () -> new FakeStreamEngine.Point(false, 0.3f, 0.3f);
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> samples.size() >= 5);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.RUNNING);
        }
        assertThat(samples).allSatisfy(sample -> assertThat(sample.valid()).isFalse());
    }

    @Test
    void nonFinitePositionsGiveInvalidSamples() throws InterruptedException {
        engine.points = () -> new FakeStreamEngine.Point(true, Float.NaN, 0.5f);
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> samples.size() >= 5);
        }
        assertThat(samples).allSatisfy(sample -> assertThat(sample.valid()).isFalse());
    }

    @Test
    void silentTrackerSendsInvalidSamplesWithoutChangingTheStatus() throws InterruptedException {
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> samples.size() >= 2);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.RUNNING);
        }
        assertThat(samples).allSatisfy(sample -> assertThat(sample.valid()).isFalse());
        assertThat(samples.get(1).timestampNanos() - samples.get(0).timestampNanos())
            .isGreaterThanOrEqualTo(TobiiFfmGazeSource.STALE_AFTER.toNanos());
    }

    @Test
    void noTrackerIsUnavailableWithoutCrashingAndLeavesNothingOpen() throws InterruptedException {
        engine.urls = List.of();
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> samples.size() >= 3);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.UNAVAILABLE);
        }
        assertThat(samples).allSatisfy(sample -> assertThat(sample.valid()).isFalse());
        assertThat(engine.openHandles).hasValue(0);
        assertThat(engine.apisCreated).hasValue(1);
    }

    @Test
    void trackerPluggedLaterIsFound() throws InterruptedException {
        engine.urls = List.of();
        engine.points = FakeStreamEngine.moving();
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> source.status() == GazeSourceStatus.UNAVAILABLE);
            engine.urls = List.of("tobii-ttp://plugged");
            await(() -> samples.stream().anyMatch(GazeSample::valid));

            assertThat(source.status()).isEqualTo(GazeSourceStatus.RUNNING);
        }
        assertThat(engine.openHandles).hasValue(0);
    }

    @Test
    void reconnectsAfterAnUnplug() throws InterruptedException {
        engine.points = FakeStreamEngine.moving();
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> samples.stream().anyMatch(GazeSample::valid));

            engine.reconnectResult = StreamEngine.ERROR_CONNECTION_FAILED;
            engine.processResult = StreamEngine.ERROR_CONNECTION_FAILED;
            await(() -> source.status() == GazeSourceStatus.UNAVAILABLE && engine.reconnects.get() >= 2);
            int beforeReplug = samples.size();
            assertThat(samples.get(beforeReplug - 1).valid()).isFalse();

            engine.reconnectResult = StreamEngine.NO_ERROR;
            engine.processResult = StreamEngine.NO_ERROR;
            await(() -> samples.stream().skip(beforeReplug).anyMatch(GazeSample::valid));

            assertThat(source.status()).isEqualTo(GazeSourceStatus.RUNNING);
        }
        assertThat(engine.openHandles).hasValue(0);
    }

    @Test
    void aConnectedButSilentTrackerIsReportedUnavailable() throws InterruptedException {
        engine.points = FakeStreamEngine.moving();
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> samples.stream().anyMatch(GazeSample::valid));
            assertThat(source.status()).isEqualTo(GazeSourceStatus.RUNNING);

            engine.points = () -> null; // the driver reports no error but sends nothing (unplugged, service alive)
            await(() -> source.status() == GazeSourceStatus.UNAVAILABLE);

            engine.points = FakeStreamEngine.moving();
            await(() -> source.status() == GazeSourceStatus.RUNNING);
        }
        assertThat(engine.openHandles).hasValue(0);
    }

    @Test
    void persistentReconnectionFailuresEnumerateTheDevicesAgain() throws InterruptedException {
        engine.points = FakeStreamEngine.moving();
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> samples.stream().anyMatch(GazeSample::valid));
            int apis = engine.apisCreated.get();

            engine.reconnectResult = StreamEngine.ERROR_CONNECTION_FAILED;
            engine.processResult = StreamEngine.ERROR_CONNECTION_FAILED;
            // A replaced tracker: after MAX_RECONNECTS failures, a new API and a new enumeration.
            await(() -> engine.apisCreated.get() > apis);
            assertThat(engine.reconnects.get()).isGreaterThanOrEqualTo(TobiiFfmGazeSource.MAX_RECONNECTS);
        }
        assertThat(engine.openHandles).hasValue(0);
    }

    @Test
    void unexpectedErrorRecreatesTheConnection() throws InterruptedException {
        engine.processResult = 1; // TOBII_ERROR_INTERNAL
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(samples::add);
            await(() -> engine.apisCreated.get() >= 2);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.UNAVAILABLE);
        }
        assertThat(engine.openHandles).hasValue(0);
    }

    @Test
    void libraryThatCannotBeLoadedMakesTheSourceUnavailable() throws InterruptedException {
        AtomicInteger loads = new AtomicInteger();
        TobiiFfmGazeSource.EngineLoader broken = () -> {
            loads.incrementAndGet();
            throw new StreamEngineException("checksum mismatch", -1);
        };
        try (TobiiFfmGazeSource source = new TobiiFfmGazeSource(broken, () -> SECONDARY_SCREEN, System::nanoTime,
            true, FAST_RETRY)) {
            assertThatCode(() -> source.start(samples::add)).doesNotThrowAnyException();
            await(() -> samples.size() >= 2);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.UNAVAILABLE);
        }
        assertThat(samples).allSatisfy(sample -> assertThat(sample.valid()).isFalse());
        assertThat(loads).hasValue(1);
    }

    @Test
    void nativeLinkageErrorMakesTheSourceUnavailable() throws InterruptedException {
        TobiiFfmGazeSource.EngineLoader broken = () -> {
            throw new UnsatisfiedLinkError("cannot open shared object file");
        };
        try (TobiiFfmGazeSource source = new TobiiFfmGazeSource(broken, () -> SECONDARY_SCREEN, System::nanoTime,
            true, FAST_RETRY)) {
            source.start(samples::add);
            await(() -> source.status() == GazeSourceStatus.UNAVAILABLE);
        }
    }

    @Test
    void unsupportedPlatformIsUnavailableWithoutLoadingTheLibrary() {
        AtomicInteger loads = new AtomicInteger();
        try (TobiiFfmGazeSource source = new TobiiFfmGazeSource(() -> {
            loads.incrementAndGet();
            return engine;
        }, () -> SECONDARY_SCREEN, System::nanoTime, false, FAST_RETRY)) {
            source.start(samples::add);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.UNAVAILABLE);
        }
        assertThat(loads).hasValue(0);
        assertThat(samples).isEmpty();
    }

    @Test
    void defaultLoaderRefusesUnsupportedPlatforms() {
        for (String[] platform : new String[][] {{"Mac OS X", "aarch64"}, {"Mac OS X", "x86_64"}, {"Linux", "aarch64"}}) {
            TobiiFfmGazeSource.EngineLoader loader = TobiiFfmGazeSource.defaultLoader(platform[0], platform[1],
                java.nio.file.Path.of(System.getProperty("user.home")));
            org.assertj.core.api.Assertions.assertThatThrownBy(loader::load)
                .isInstanceOf(StreamEngineException.class).hasMessageContaining("No Tobii Stream Engine");
        }
    }

    @Test
    void restartsAfterStopWithTheSameLibrary() throws InterruptedException {
        AtomicInteger loads = new AtomicInteger();
        engine.points = FakeStreamEngine.moving();
        try (TobiiFfmGazeSource source = new TobiiFfmGazeSource(() -> {
            loads.incrementAndGet();
            return engine;
        }, () -> SECONDARY_SCREEN, System::nanoTime, true, FAST_RETRY)) {
            source.start(samples::add);
            await(() -> !samples.isEmpty());
            source.stop();
            assertThat(engine.openHandles).hasValue(0);
            samples.clear();

            source.start(samples::add);
            await(() -> samples.stream().anyMatch(GazeSample::valid));
        }
        assertThat(loads).hasValue(1);
        assertThat(engine.openHandles).hasValue(0);
    }

    /** End to end: without a tracker, a fixation on a target covering the screen never completes. */
    @Test
    void noFixationCompletesWithoutATracker() throws InterruptedException {
        engine.urls = List.of();
        SampleQueue queue = new SampleQueue();
        GazeDispatcher dispatcher = new GazeDispatcher();
        AtomicInteger fired = new AtomicInteger();
        DwellDetector dwell = new DwellDetector(Duration.ofMillis(100), false, fired::incrementAndGet);
        dispatcher.register(new GazeTarget() {
            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public boolean contains(double x, double y) {
                return true;
            }
        }, dwell);
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(queue);
            long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(400);
            while (System.nanoTime() < end) {
                dispatcher.dispatchAll(queue.drain());
                dwell.tick(System.nanoTime());
                TimeUnit.MILLISECONDS.sleep(16);
            }
        }

        assertThat(fired).hasValue(0);
        assertThat(dwell.isGazed()).isFalse();
    }

    /** A tracker unplugged under the gaze ends the fixation after the dispatcher's grace period. */
    @Test
    void unplugUnderTheGazeEndsTheFixation() throws InterruptedException {
        engine.points = () -> new FakeStreamEngine.Point(true, 0.5f, 0.5f);
        SampleQueue queue = new SampleQueue();
        GazeDispatcher dispatcher = new GazeDispatcher();
        AtomicInteger fired = new AtomicInteger();
        DwellDetector dwell = new DwellDetector(Duration.ofSeconds(10), false, fired::incrementAndGet);
        dispatcher.register(new GazeTarget() {
            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public boolean contains(double x, double y) {
                return true;
            }
        }, dwell);
        try (TobiiFfmGazeSource source = source(engine)) {
            source.start(queue);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!dwell.isGazed() && System.nanoTime() < deadline) {
                dispatcher.dispatchAll(queue.drain());
                TimeUnit.MILLISECONDS.sleep(16);
            }
            assertThat(dwell.isGazed()).isTrue();

            engine.reconnectResult = StreamEngine.ERROR_CONNECTION_FAILED;
            engine.processResult = StreamEngine.ERROR_CONNECTION_FAILED;
            deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (dwell.isGazed() && System.nanoTime() < deadline) {
                dispatcher.dispatchAll(queue.drain());
                TimeUnit.MILLISECONDS.sleep(16);
            }
        }
        assertThat(dwell.isGazed()).isFalse();
        assertThat(fired).hasValue(0);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            TimeUnit.MILLISECONDS.sleep(5);
        }
        assertThat(condition.getAsBoolean()).as("condition reached within 5 s").isTrue();
    }
}
