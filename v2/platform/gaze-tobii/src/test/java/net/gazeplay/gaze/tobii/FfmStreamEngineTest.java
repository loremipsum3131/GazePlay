package net.gazeplay.gaze.tobii;

import net.gazeplay.gaze.GazeSample;
import net.gazeplay.gaze.GazeSourceStatus;
import net.gazeplay.gaze.ScreenGeometry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The FFM binding, with the real Stream Engine on Windows and Linux x64. No tracker is expected: the tests
 * check that the library loads from the private folder, that every function links, and that a missing
 * tracker is reported without exception or leak. The library is extracted into a temporary folder or into
 * the test's own {@code user.home}, never the real one.
 */
class FfmStreamEngineTest {

    @TempDir
    Path base;

    /** {@code tobii_gaze_point_t}: int64 timestamp, int validity, float[2] position (checked in the JNI binary). */
    @Test
    void gazePointLayoutMatchesTheCStructure() {
        assertThat(FfmStreamEngine.GAZE_POINT.byteSize()).isEqualTo(24);
        assertThat(FfmStreamEngine.VALIDITY_OFFSET).isEqualTo(8);
        assertThat(FfmStreamEngine.POSITION_OFFSET).isEqualTo(12);
    }

    @Test
    void readsAGazePoint() {
        List<String> received = new ArrayList<>();
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment point = arena.allocate(FfmStreamEngine.GAZE_POINT);
            point.set(JAVA_LONG, 0, 123_456L);
            point.set(JAVA_INT, 8, FfmStreamEngine.VALIDITY_VALID);
            point.set(JAVA_FLOAT, 12, 0.25f);
            point.set(JAVA_FLOAT, 16, 0.75f);
            FfmStreamEngine.readGazePoint(point, (valid, x, y) -> received.add(valid + " " + x + " " + y));

            point.set(JAVA_INT, 8, 0); // TOBII_VALIDITY_INVALID
            FfmStreamEngine.readGazePoint(point, (valid, x, y) -> received.add(valid + " " + x + " " + y));
        }
        assertThat(received).containsExactly("true 0.25 0.75", "false 0.25 0.75");
    }

    @Test
    void refusesARelativePath() {
        assertThatThrownBy(() -> FfmStreamEngine.load(Path.of("libtobii_stream_engine.so")))
            .isInstanceOf(StreamEngineException.class).hasMessageContaining("relative");
    }

    @Test
    void refusesAFileThatIsNotALibrary() throws Exception {
        Path notALibrary = Files.writeString(base.resolve("libtobii_stream_engine.so"), "not a library");

        assertThatThrownBy(() -> FfmStreamEngine.load(notALibrary.toAbsolutePath()))
            .isInstanceOf(StreamEngineException.class);
    }

    @Test
    void realLibraryLoadsAndReportsAMissingTrackerWithoutLeaking() throws Exception {
        StreamEngineLibrary library = currentLibrary();
        FfmStreamEngine engine = FfmStreamEngine.load(library.extract(base, getClass().getClassLoader()));

        assertThat(engine.version()).isEqualTo(library.version());
        try (StreamEngine.Api api = engine.createApi()) {
            assumeTrue(api.localDeviceUrls().isEmpty(), "no Tobii eye tracker connected");
            assertThatThrownBy(() -> api.connect("tobii-ttp://gazeplay-test-missing", (valid, x, y) -> { }))
                .isInstanceOf(StreamEngineException.class)
                .satisfies(e -> assertThat(((StreamEngineException) e).errorCode())
                    .isEqualTo(StreamEngine.ERROR_CONNECTION_FAILED));
            assertThat(engine.openHandles()).isEqualTo(1);
        }
        assertThat(engine.openHandles()).isZero();
    }

    /** The whole source, as created by the application, with the real library and no tracker. */
    @Test
    void realSourceWithoutTrackerIsUnavailableAndStopsCleanly() throws Exception {
        StreamEngineLibrary library = currentLibrary();
        FfmStreamEngine engine = FfmStreamEngine.load(library.extract(base, getClass().getClassLoader()));
        try (StreamEngine.Api api = engine.createApi()) {
            assumeTrue(api.localDeviceUrls().isEmpty(), "no Tobii eye tracker connected");
        }
        List<GazeSample> samples = new CopyOnWriteArrayList<>();
        try (TobiiFfmGazeSource source = new TobiiFfmGazeSource(() -> engine, () -> new ScreenGeometry(0, 0, 1920, 1080),
            System::nanoTime, true, TobiiFfmGazeSource.DEFAULT_RETRY_PERIOD)) {
            source.start(samples::add);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (source.status() != GazeSourceStatus.UNAVAILABLE && System.nanoTime() < deadline) {
                TimeUnit.MILLISECONDS.sleep(10);
            }
            assertThat(source.status()).isEqualTo(GazeSourceStatus.UNAVAILABLE);
            TimeUnit.MILLISECONDS.sleep(300);
        }

        assertThat(samples).isNotEmpty().allSatisfy(sample -> assertThat(sample.valid()).isFalse());
        assertThat(engine.openHandles()).isZero();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
        while (readerThreadAlive() && System.nanoTime() < deadline) {
            TimeUnit.MILLISECONDS.sleep(10);
        }
        assertThat(readerThreadAlive()).as("reader thread ended").isFalse();
    }

    private static boolean readerThreadAlive() {
        return Thread.getAllStackTraces().keySet().stream()
            .anyMatch(thread -> thread.getName().equals("gazeplay-tobii-ffm") && thread.isAlive());
    }

    /** The default loader extracts under the (redirected) user.home, in the GazePlay v2 folder. */
    @Test
    void defaultLoaderExtractsIntoTheGazePlayFolderOfTheUser() throws Exception {
        StreamEngineLibrary library = currentLibrary();
        String os = System.getProperty("os.name");
        Path home = base.resolve("home");

        StreamEngine engine = TobiiFfmGazeSource.defaultLoader(os, System.getProperty("os.arch"), home).load();

        assertThat(engine.version()).isEqualTo(library.version());
        Path extracted = StreamEngineLibrary.defaultDirectory(os, home).resolve(library.sha256().substring(0, 16))
            .resolve(library.fileName());
        assertThat(extracted).isRegularFile();
    }

    private static StreamEngineLibrary currentLibrary() {
        var library = StreamEngineLibrary.forPlatform(System.getProperty("os.name"), System.getProperty("os.arch"));
        assumeTrue(library.isPresent(), "Tobii Stream Engine exists for Windows and Linux x64 only");
        return library.get();
    }
}
