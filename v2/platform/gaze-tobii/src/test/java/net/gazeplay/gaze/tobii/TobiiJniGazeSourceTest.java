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
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

class TobiiJniGazeSourceTest {

    private static final ScreenGeometry SECONDARY_SCREEN = new ScreenGeometry(1920, 0, 1280, 1024);

    /** A tracker whose position moves at every call, like a real eye. */
    private static TobiiBridge movingTracker() {
        AtomicInteger calls = new AtomicInteger();
        return () -> {
            float step = (calls.incrementAndGet() % 100) / 100f;
            return new float[] {step, 1 - step};
        };
    }

    /** Clock advancing 50 ms per reading, so that time-based checks run fast. */
    private static AtomicLong fastClock() {
        return new AtomicLong();
    }

    @Nested
    class Contract extends GazeSourceContract {
        @Override
        protected GazeSource createSource() {
            return new TobiiJniGazeSource(movingTracker(), () -> SECONDARY_SCREEN, System::nanoTime, true);
        }
    }

    private final List<GazeSample> samples = new CopyOnWriteArrayList<>();

    @Test
    void convertsRatiosWithTheCurrentScreen() throws InterruptedException {
        TobiiBridge fixedRatios = () -> new float[] {0.5f, 0.25f};
        AtomicLong clock = fastClock();
        try (TobiiJniGazeSource source = new TobiiJniGazeSource(fixedRatios, () -> SECONDARY_SCREEN,
            () -> clock.addAndGet(1_000_000), true)) {
            source.start(samples::add);
            await(() -> !samples.isEmpty());
        }

        GazeSample first = samples.get(0);
        assertThat(first.valid()).isTrue();
        assertThat(first.screenX()).isEqualTo(1920 + 640);
        assertThat(first.screenY()).isEqualTo(256);
        assertThat(first.sourceId()).isEqualTo("tobii");
    }

    @Test
    void unsupportedPlatformIsUnavailableWithoutTouchingTheNativeLibrary() {
        AtomicInteger calls = new AtomicInteger();
        try (TobiiJniGazeSource source = new TobiiJniGazeSource(() -> {
            calls.incrementAndGet();
            return new float[] {0, 0};
        }, () -> SECONDARY_SCREEN, System::nanoTime, false)) {
            source.start(samples::add);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.UNAVAILABLE);
        }
        assertThat(calls).hasValue(0);
        assertThat(samples).isEmpty();
    }

    @Test
    void nativeFailureMakesTheSourceUnavailableWithoutCrashing() throws InterruptedException {
        TobiiBridge broken = () -> {
            throw new UnsatisfiedLinkError("no tobii_stream_engine in java.library.path");
        };
        try (TobiiJniGazeSource source = new TobiiJniGazeSource(broken, () -> SECONDARY_SCREEN, System::nanoTime, true)) {
            source.start(samples::add);
            await(() -> samples.size() >= 3);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.UNAVAILABLE);
        }
        assertThat(samples).allSatisfy(sample -> assertThat(sample.valid()).isFalse());
    }

    /** The legacy bridge returns its initial value (0.5, 0.5) forever when no tracker is connected. */
    @Test
    void bridgeInitialValueIsNeverAValidGaze() throws InterruptedException {
        TobiiBridge noTracker = () -> new float[] {0.5f, 0.5f};
        try (TobiiJniGazeSource source = new TobiiJniGazeSource(noTracker, () -> SECONDARY_SCREEN, System::nanoTime, true)) {
            source.start(samples::add);
            await(() -> samples.size() >= 5);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.UNAVAILABLE);
        }
        assertThat(samples).allSatisfy(sample -> assertThat(sample.valid()).isFalse());
    }

    /** End to end: without a tracker, a fixation on a target at the screen centre never completes. */
    @Test
    void noFixationCompletesWithoutATracker() throws InterruptedException {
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
                return true; // the whole screen, centre included
            }
        }, dwell);
        try (TobiiJniGazeSource source = new TobiiJniGazeSource(() -> new float[] {0.5f, 0.5f},
            () -> SECONDARY_SCREEN, System::nanoTime, true)) {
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

    /** A position frozen elsewhere means the gaze is lost, not that the tracker is missing. */
    @Test
    void frozenPositionElsewhereIsALostGazeWithoutChangingTheStatus() throws InterruptedException {
        TobiiBridge stillPosition = () -> new float[] {0.25f, 0.75f};
        AtomicLong clock = fastClock();
        try (TobiiJniGazeSource source = new TobiiJniGazeSource(stillPosition, () -> SECONDARY_SCREEN,
            () -> clock.addAndGet(TimeUnit.MILLISECONDS.toNanos(50)), true)) {
            source.start(samples::add);
            await(() -> samples.stream().anyMatch(sample -> !sample.valid()));

            assertThat(source.status()).isEqualTo(GazeSourceStatus.RUNNING);
        }
        // 2 s of frozen position at 50 ms per poll: at most 41 valid samples before the gaze is declared lost.
        assertThat(samples.stream().filter(GazeSample::valid).count()).isBetween(1L, 41L);
    }

    @Test
    void supportsOnlyWindowsAndLinuxX64() {
        assertThat(TobiiJniGazeSource.isSupported("Windows 11", "amd64")).isTrue();
        assertThat(TobiiJniGazeSource.isSupported("Linux", "amd64")).isTrue();
        assertThat(TobiiJniGazeSource.isSupported("Linux", "x86_64")).isTrue();
        assertThat(TobiiJniGazeSource.isSupported("Linux", "aarch64")).isFalse();
        assertThat(TobiiJniGazeSource.isSupported("Mac OS X", "aarch64")).isFalse();
        assertThat(TobiiJniGazeSource.isSupported("Mac OS X", "x86_64")).isFalse();
        assertThat(TobiiJniGazeSource.isSupported("Windows 10", "x86")).isFalse();
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            TimeUnit.MILLISECONDS.sleep(5);
        }
        assertThat(condition.getAsBoolean()).as("condition reached within 5 s").isTrue();
    }
}
