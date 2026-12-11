package net.gazeplay.gaze.tobii;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class StreamEngineLibraryTest {

    private static final ClassLoader LOADER = StreamEngineLibraryTest.class.getClassLoader();

    @TempDir
    Path base;

    @Test
    void choosesTheBinaryOfThePlatform() {
        assertThat(StreamEngineLibrary.forPlatform("Linux", "amd64")).contains(StreamEngineLibrary.LINUX_X64);
        assertThat(StreamEngineLibrary.forPlatform("Windows 11", "amd64")).contains(StreamEngineLibrary.WINDOWS_X64);
        assertThat(StreamEngineLibrary.forPlatform("Mac OS X", "aarch64")).isEmpty();
        assertThat(StreamEngineLibrary.forPlatform("Mac OS X", "x86_64")).isEmpty();
        assertThat(StreamEngineLibrary.forPlatform("Linux", "aarch64")).isEmpty();
        assertThat(StreamEngineLibrary.forPlatform("Windows 10", "x86")).isEmpty();
    }

    /** Never the folder of the JNI library ({@code .tobiiStreamEngineForJava}), shared with v1 (ADR-0010). */
    @Test
    void extractsUnderAGazePlayV2FolderOfTheUser() {
        Path home = Path.of("/home/someone");
        assertThat(StreamEngineLibrary.defaultDirectory("Linux", home))
            .isEqualTo(home.resolve(".local/share/GazePlay/v2/native/tobii-stream-engine"));
        assertThat(StreamEngineLibrary.defaultDirectory("Windows 11", home))
            .isEqualTo(home.resolve("AppData").resolve("Local").resolve("GazePlay").resolve("v2").resolve("native")
                .resolve("tobii-stream-engine"));
        assertThat(StreamEngineLibrary.defaultDirectory("Windows 11", home).toString())
            .doesNotContain(".tobiiStreamEngineForJava");
    }

    @Test
    void bundledBinariesMatchTheirChecksums() throws IOException {
        for (StreamEngineLibrary library : new StreamEngineLibrary[] {StreamEngineLibrary.LINUX_X64,
            StreamEngineLibrary.WINDOWS_X64}) {
            try (var in = LOADER.getResourceAsStream(library.resource())) {
                assertThat(in).as(library.resource()).isNotNull();
                assertThat(StreamEngineLibrary.sha256(in.readAllBytes())).isEqualTo(library.sha256());
            }
        }
    }

    @Test
    void extractsIntoAPrivateFolderNamedAfterTheChecksum() throws Exception {
        Path file = StreamEngineLibrary.LINUX_X64.extract(base, LOADER);

        assertThat(file).isAbsolute().hasFileName("libtobii_stream_engine.so");
        assertThat(file.getParent()).isEqualTo(base.toAbsolutePath().resolve("f801a804cffadca4"));
        assertThat(StreamEngineLibrary.sha256(file)).isEqualTo(StreamEngineLibrary.LINUX_X64.sha256());
        assertThat(file.getParent()).isDirectoryNotContaining("glob:**.tmp");
        if (isPosix()) {
            assertThat(Files.getPosixFilePermissions(file.getParent()))
                .isEqualTo(PosixFilePermissions.fromString("rwx------"));
            assertThat(Files.getPosixFilePermissions(file))
                .doesNotContain(PosixFilePermission.GROUP_WRITE, PosixFilePermission.OTHERS_WRITE);
        }
    }

    @Test
    void reusesAnIdenticalFile() throws Exception {
        Path first = StreamEngineLibrary.LINUX_X64.extract(base, LOADER);
        var modified = Files.getLastModifiedTime(first);
        Path second = StreamEngineLibrary.LINUX_X64.extract(base, LOADER);

        assertThat(second).isEqualTo(first);
        assertThat(Files.getLastModifiedTime(second)).isEqualTo(modified);
    }

    @Test
    void replacesAModifiedFile() throws Exception {
        Path file = StreamEngineLibrary.LINUX_X64.extract(base, LOADER);
        Files.writeString(file, "tampered");

        Path again = StreamEngineLibrary.LINUX_X64.extract(base, LOADER);

        assertThat(StreamEngineLibrary.sha256(again)).isEqualTo(StreamEngineLibrary.LINUX_X64.sha256());
    }

    @Test
    void refusesABinaryThatDoesNotMatchItsChecksum() {
        StreamEngineLibrary wrong = new StreamEngineLibrary(StreamEngineLibrary.LINUX_X64.resource(),
            "libtobii_stream_engine.so", "0".repeat(64), "3.0.4.6031");

        assertThatThrownBy(() -> wrong.extract(base, LOADER)).isInstanceOf(StreamEngineException.class)
            .hasMessageContaining("SHA-256");
        assertThat(base.resolve("0000000000000000")).isEmptyDirectory();
    }

    @Test
    void refusesAMissingResource() {
        StreamEngineLibrary missing = new StreamEngineLibrary("lib/tobii/x64/missing.so", "missing.so", "0".repeat(64), "0");

        assertThatThrownBy(() -> missing.extract(base, LOADER)).isInstanceOf(StreamEngineException.class)
            .hasMessageContaining("not found");
    }

    @Test
    void removesWriteAccessOfOtherAccounts() throws Exception {
        assumeTrue(isPosix(), "POSIX permissions");
        Path directory = base.resolve("f801a804cffadca4");
        Files.createDirectories(directory);
        Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwxrwxrwx"));

        Path file = StreamEngineLibrary.LINUX_X64.extract(base, LOADER);

        assertThat(Files.getPosixFilePermissions(file.getParent()))
            .doesNotContain(PosixFilePermission.GROUP_WRITE, PosixFilePermission.OTHERS_WRITE);
    }

    @Test
    void refusesASymbolicLinkAsFolder() throws Exception {
        assumeTrue(isPosix(), "symbolic links");
        Path elsewhere = Files.createDirectory(base.resolve("elsewhere"));
        Path root = Files.createDirectory(base.resolve("root"));
        Files.createSymbolicLink(root.resolve("f801a804cffadca4"), elsewhere);

        assertThatThrownBy(() -> StreamEngineLibrary.LINUX_X64.extract(root, LOADER))
            .isInstanceOf(StreamEngineException.class);
        assertThat(elsewhere).isEmptyDirectory();
    }

    @Test
    void extractsUnderTheHomeFolderWhenEveryFolderIsPrivate() throws Exception {
        Path home = Files.createDirectory(base.resolve("home"));
        Path folder = StreamEngineLibrary.defaultDirectory("Linux", home);

        Path file = StreamEngineLibrary.LINUX_X64.extract(folder, home, LOADER);

        assertThat(file).startsWith(folder);
        StreamEngineLibrary.checkPrivate(file);
    }

    @Test
    void refusesASymbolicLinkBetweenTheHomeFolderAndTheBinary() throws Exception {
        assumeTrue(isPosix(), "symbolic links");
        Path home = Files.createDirectory(base.resolve("home"));
        Path elsewhere = Files.createDirectory(base.resolve("elsewhere"));
        Files.createDirectories(home.resolve(".local"));
        Files.createSymbolicLink(home.resolve(".local/share"), elsewhere);

        assertThatThrownBy(() -> StreamEngineLibrary.LINUX_X64.extract(
            StreamEngineLibrary.defaultDirectory("Linux", home), home, LOADER))
            .isInstanceOf(StreamEngineException.class);
        assertThat(elsewhere).isEmptyDirectory();
    }

    @Test
    void refusesAFolderAboveTheBinaryThatOtherAccountsCanModify() throws Exception {
        assumeTrue(isPosix(), "POSIX permissions");
        Path home = Files.createDirectory(base.resolve("home"));
        Path local = Files.createDirectories(home.resolve(".local"));
        Files.setPosixFilePermissions(local, PosixFilePermissions.fromString("rwxrwxrwx"));

        assertThatThrownBy(() -> StreamEngineLibrary.LINUX_X64.extract(
            StreamEngineLibrary.defaultDirectory("Linux", home), home, LOADER))
            .isInstanceOf(StreamEngineException.class);
        assertThat(Files.getPosixFilePermissions(local)).as("an ancestor is never changed")
            .contains(PosixFilePermission.OTHERS_WRITE);
        assertThat(local).isEmptyDirectory();
    }

    @Test
    void refusesAFolderOutsideTheHomeFolder() {
        assertThatThrownBy(() -> StreamEngineLibrary.LINUX_X64.extract(base.resolve("a"), base.resolve("b"), LOADER))
            .isInstanceOf(StreamEngineException.class);
    }

    private boolean isPosix() {
        return base.getFileSystem().supportedFileAttributeViews().contains("posix");
    }
}
