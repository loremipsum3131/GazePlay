package net.gazeplay.gaze.tobii;

import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSource;
import net.gazeplay.gaze.GazeSourceContract;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.gaze.ScreenGeometry;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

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

    /** The legacy bridge returns the screen centre forever when no tracker is connected. */
    @Test
    void frozenCentreIsReportedAndNeverDeliveredAsAValidGaze() throws InterruptedException {
        TobiiBridge noTracker = () -> new float[] {0.5f, 0.5f};
        AtomicLong clock = fastClock();
        try (TobiiJniGazeSource source = new TobiiJniGazeSource(noTracker, () -> SECONDARY_SCREEN,
            () -> clock.addAndGet(TimeUnit.MILLISECONDS.toNanos(50)), true)) {
            source.start(samples::add);
            await(() -> source.status() == GazeSourceStatus.UNAVAILABLE);

            assertThat(source.status()).isEqualTo(GazeSourceStatus.UNAVAILABLE);
            int countWhenDetected = samples.size();
            await(() -> samples.size() >= countWhenDetected + 3);
            assertThat(samples.subList(countWhenDetected, samples.size()))
                .allSatisfy(sample -> assertThat(sample.valid()).isFalse());
        }
        // 2 s of frozen position at 50 ms per poll: about 40 valid samples before detection, never more.
        assertThat(samples.stream().filter(GazeSample::valid).count()).isLessThanOrEqualTo(41);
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
