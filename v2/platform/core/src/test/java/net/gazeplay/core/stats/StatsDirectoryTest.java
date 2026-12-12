package net.gazeplay.core.stats;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatsDirectoryTest {

    @TempDir
    Path temp;

    private Path statistics() {
        return temp.resolve("GazePlay").resolve("statistics");
    }

    private Path copyV1File() throws IOException {
        Path day = statistics().resolve("creampie").resolve("2024-03-05");
        Files.createDirectories(day);
        Path file = day.resolve("2024-03-05-10-15-30-replayData.json");
        try (InputStream in = Objects.requireNonNull(
            getClass().getResourceAsStream("2024-03-05-10-15-30-replayData.json"))) {
            Files.copy(in, file);
        }
        // v1 images next to it: exported and deleted, never read.
        Files.write(day.resolve("2024-03-05-10-15-30-heatmap.png"), new byte[] {1, 2, 3});
        return file;
    }

    @Test
    void theDefaultDirectoryIsTheV1One() {
        assertThat(StatsDirectory.defaultDirectory(Path.of("/home/u"))).isEqualTo(Path.of("/home/u/GazePlay/statistics"));
    }

    @Test
    void savesUnderTheV1NameAndDay() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        Path file = directory.save(SessionFormatTest.sample());
        assertThat(file).isEqualTo(statistics().resolve("ColoredBubbles/2026-12-11/2026-12-11-14-03-05-session.json"));
        assertThat(Files.readString(file, StandardCharsets.UTF_8)).startsWith("{\"format\":\"gazeplay-stats\"");
        // A second game in the same second gets its own file; no temporary file is left.
        Path second = directory.save(SessionFormatTest.sample());
        assertThat(second.getFileName()).hasToString("2026-12-11-14-03-05-1-session.json");
        try (Stream<Path> files = Files.list(file.getParent())) {
            assertThat(files).hasSize(2);
        }
    }

    @Test
    void aGameWithoutV1NameUsesItsId() throws IOException {
        SessionRecord sample = SessionFormatTest.sample();
        SessionRecord v2Only = new SessionRecord(2, "new-game", "", "", 1, sample.start(), sample.end(), 0, 0,
            0, 0, 0, List.of(), new GazeTrace());
        assertThat(StatsDirectory.folderName(v2Only)).isEqualTo("new-game");
        SessionRecord strange = new SessionRecord(2, "odd", "../../etc", "", 1, sample.start(), sample.end(), 0, 0,
            0, 0, 0, List.of(), new GazeTrace());
        assertThat(StatsDirectory.folderName(strange)).isEqualTo("odd");
    }

    @Test
    void listsV1AndV2GamesMostRecentFirstAndSkipsBrokenFiles() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        directory.save(SessionFormatTest.sample());
        copyV1File();
        Path day = statistics().resolve("Ninja").resolve("2025-01-01");
        Files.createDirectories(day);
        Files.writeString(day.resolve("2025-01-01-10-00-00-session.json"), "{\"format\":\"gazeplay-stats\",\"vers");
        Files.write(day.resolve("2025-01-01-11-00-00-session.json"), new byte[] {(byte) 0xff, (byte) 0xfe, '{'});
        Files.writeString(day.resolve("notes.json"), "{}");
        // Too large: never read (sparse file, nothing written to disk).
        try (RandomAccessFile huge = new RandomAccessFile(day.resolve("2025-01-01-12-00-00-replayData.json").toFile(), "rw")) {
            huge.setLength(StatsDirectory.MAX_FILE_BYTES + 1);
        }

        List<StatsDirectory.StoredSession> sessions = directory.list();
        assertThat(sessions).extracting(s -> s.summary().gameName()).containsExactly("ColoredBubbles", "Creampie");
        assertThat(sessions.get(1).summary().formatVersion()).isEqualTo(1);
        assertThat(sessions.get(1).summary().trace().size()).isZero();

        SessionRecord full = directory.load(sessions.get(1).file());
        assertThat(full.trace().size()).isEqualTo(4);
    }

    @Test
    void anEmptyOrMissingDirectoryHasNoGames() {
        assertThat(new StatsDirectory(statistics()).list()).isEmpty();
    }

    @Test
    void readsNothingOutsideTheDirectory() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        Path outside = temp.resolve("2024-03-05-10-15-30-replayData.json");
        Files.writeString(outside, "{}");
        assertThatThrownBy(() -> directory.load(outside)).hasMessageContaining("Outside");
        assertThatThrownBy(() -> directory.load(statistics().resolve("../2024-03-05-10-15-30-replayData.json")))
            .hasMessageContaining("Outside");
    }

    @Test
    void neverFollowsSymbolicLinks() throws IOException {
        Path secret = temp.resolve("secret");
        Files.createDirectories(secret.resolve("2024-03-05"));
        try (InputStream in = Objects.requireNonNull(
            getClass().getResourceAsStream("2024-03-05-10-15-30-replayData.json"))) {
            Files.copy(in, secret.resolve("2024-03-05/2024-03-05-10-15-30-replayData.json"));
        }
        Files.createDirectories(statistics());
        Path link;
        try {
            link = Files.createSymbolicLink(statistics().resolve("linked"), secret);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system
        }
        StatsDirectory directory = new StatsDirectory(statistics());
        assertThat(directory.list()).isEmpty();
        assertThatThrownBy(() -> directory.load(link.resolve("2024-03-05/2024-03-05-10-15-30-replayData.json")))
            .hasMessageContaining("link");
        assertThat(directory.deleteAll()).isEqualTo(1);
        assertThat(secret.resolve("2024-03-05/2024-03-05-10-15-30-replayData.json")).exists();
    }

    @Test
    void aStatisticsDirectoryThatIsALinkIsNeitherWrittenNorRead() throws IOException {
        Path secret = Files.createDirectories(temp.resolve("secret"));
        Files.createDirectories(statistics().getParent());
        try {
            Files.createSymbolicLink(statistics(), secret);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system
        }
        StatsDirectory directory = new StatsDirectory(statistics());

        assertThatThrownBy(() -> directory.save(SessionFormatTest.sample())).hasMessageContaining("Link");
        assertThat(secret).isEmptyDirectory();
        assertThat(directory.list()).isEmpty();
        assertThatThrownBy(directory::deleteAll).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> directory.exportZip(temp.resolve("out.zip"))).isInstanceOf(IOException.class);
    }

    /** With the GazePlay folder as root, a link between it and the directory is still refused. */
    @Test
    void aLinkBetweenTheRootAndTheDirectoryIsRefused() throws IOException {
        Path gazePlay = Files.createDirectories(temp.resolve("GazePlay"));
        Path secret = Files.createDirectories(temp.resolve("secret"));
        Files.createDirectories(gazePlay.resolve("profiles"));
        if (!link(gazePlay.resolve("profiles/Léo"), secret)) {
            return;
        }
        StatsDirectory directory = new StatsDirectory(gazePlay.resolve("profiles/Léo/statistics"), gazePlay);

        assertThatThrownBy(() -> directory.save(SessionFormatTest.sample())).isInstanceOf(IOException.class);
        assertThat(secret).isEmptyDirectory();
        assertThat(directory.list()).isEmpty();
    }

    /** As in v1, a profile folder linked to another disk: its statistics are written there and read back. */
    @Test
    void theStatisticsOfALinkedProfileAreWrittenInItsTarget() throws IOException {
        Path profileFolder = linkedProfile();
        if (profileFolder == null) {
            return;
        }
        Path target = temp.resolve("other-disk/Léo");
        StatsDirectory directory = new StatsDirectory(profileFolder.resolve("statistics"), profileFolder);

        Path saved = directory.save(SessionFormatTest.sample());

        assertThat(target.resolve("statistics/ColoredBubbles/2026-12-11/2026-12-11-14-03-05-session.json"))
            .isRegularFile();
        assertThat(directory.list()).extracting(StatsDirectory.StoredSession::file).containsExactly(saved);
        assertThat(directory.load(saved).gameId()).isEqualTo(SessionFormatTest.sample().gameId());
    }

    /** Below the statistics directory of a linked profile, links are still never followed. */
    @Test
    void deleteAllNeverCrossesALinkInsideALinkedProfile() throws IOException {
        Path profileFolder = linkedProfile();
        if (profileFolder == null) {
            return;
        }
        StatsDirectory directory = new StatsDirectory(profileFolder.resolve("statistics"), profileFolder);
        directory.save(SessionFormatTest.sample());
        Path secret = Files.createDirectories(temp.resolve("secret/game"));
        Path kept = Files.writeString(secret.resolve("kept.txt"), "kept");
        Path statistics = temp.resolve("other-disk/Léo/statistics");
        if (!link(statistics.resolve("linked"), secret.getParent())) {
            return;
        }

        assertThat(directory.list()).hasSize(1);
        assertThat(directory.deleteAll()).as("the session file and the link").isEqualTo(2);

        assertThat(kept).hasContent("kept");
        assertThat(statistics).isEmptyDirectory();
    }

    /** An export of a linked profile is never written in its statistics, by either path. */
    @Test
    void anExportIntoTheTargetOfALinkedProfileIsRefused() throws IOException {
        Path profileFolder = linkedProfile();
        if (profileFolder == null) {
            return;
        }
        StatsDirectory directory = new StatsDirectory(profileFolder.resolve("statistics"), profileFolder);
        directory.save(SessionFormatTest.sample());
        Path real = temp.resolve("other-disk/Léo/statistics");

        assertThatThrownBy(() -> directory.exportZip(real.resolve("stats.zip"))).hasMessageContaining("inside");
        assertThatThrownBy(() -> directory.exportZip(real.resolve("ColoredBubbles/stats.zip")))
            .hasMessageContaining("inside");
        assertThatThrownBy(() -> directory.exportZip(profileFolder.resolve("statistics/stats.zip")))
            .hasMessageContaining("inside");
        Path zip = Files.createDirectories(temp.resolve("export")).resolve("stats.zip");
        assertThat(directory.exportZip(zip)).isEqualTo(1);
    }

    /** {@code GazePlay/profiles/Léo} linked to {@code other-disk/Léo}; null without symbolic links. */
    private Path linkedProfile() throws IOException {
        Path target = Files.createDirectories(temp.resolve("other-disk/Léo"));
        Path profiles = Files.createDirectories(temp.resolve("GazePlay/profiles"));
        return link(profiles.resolve("Léo"), target) ? profiles.resolve("Léo") : null;
    }

    /** Creates a symbolic link; false when this system cannot (Windows without the privilege). */
    private static boolean link(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
            return true;
        } catch (UnsupportedOperationException | IOException e) {
            return false;
        }
    }

    @Test
    void aGazePlayFolderThatIsItselfALinkIsAccepted() throws IOException {
        Path moved = Files.createDirectories(temp.resolve("other-disk/GazePlay"));
        Path link = temp.resolve("home/GazePlay");
        Files.createDirectories(link.getParent());
        try {
            Files.createSymbolicLink(link, moved);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system
        }
        StatsDirectory directory = new StatsDirectory(link.resolve("statistics"), link);

        Path saved = directory.save(SessionFormatTest.sample());

        assertThat(directory.list()).extracting(StatsDirectory.StoredSession::file).containsExactly(saved);
    }

    @Test
    void aHostileFileNeverHidesTheOthers() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        Path saved = directory.save(SessionFormatTest.sample());
        Path day = Files.createDirectories(statistics().resolve("hostile/2026-12-12"));
        // Many values outside the points: rejected by the value budget, or simply not a statistics file.
        Files.writeString(day.resolve("2026-12-12-10-00-00-session.json"),
            "{\"format\":\"gazeplay-stats\",\"junk\":[" + "[0],".repeat(400_000) + "0]}");
        Files.writeString(day.resolve("2026-12-12-10-00-01-session.json"), "[".repeat(10_000));
        Files.writeString(day.resolve("2026-12-12-10-00-02-session.json"), "\u0000");

        assertThat(directory.list()).extracting(StatsDirectory.StoredSession::file).containsExactly(saved);
    }

    @Test
    void anExportIntoALinkToTheStatisticsIsRefused() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        directory.save(SessionFormatTest.sample());
        Path link = temp.resolve("export");
        try {
            Files.createSymbolicLink(link, statistics());
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system
        }

        assertThatThrownBy(() -> directory.exportZip(link.resolve("stats.zip"))).hasMessageContaining("inside");
    }

    @Test
    void anExportLeftByACrashIsNotExported() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        directory.save(SessionFormatTest.sample());
        Files.writeString(statistics().resolve(".gazeplay-export-123.tmp"), "partial zip");
        Path zip = Files.createDirectories(temp.resolve("export")).resolve("stats.zip");

        assertThat(directory.exportZip(zip)).isEqualTo(1);
    }

    @Test
    void exportsEveryFileIntoAZip() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        directory.save(SessionFormatTest.sample());
        copyV1File();
        Path zip = temp.resolve("export").resolve("stats.zip");
        Files.createDirectories(zip.getParent());
        Files.writeString(zip, "replaced");
        assertThat(directory.exportZip(zip)).isEqualTo(3);
        List<String> names = new ArrayList<>();
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip), StandardCharsets.UTF_8)) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                names.add(entry.getName());
            }
        }
        assertThat(names).containsExactlyInAnyOrder(
            "statistics/ColoredBubbles/2026-12-11/2026-12-11-14-03-05-session.json",
            "statistics/creampie/2024-03-05/2024-03-05-10-15-30-replayData.json",
            "statistics/creampie/2024-03-05/2024-03-05-10-15-30-heatmap.png");
        try (Stream<Path> files = Files.list(zip.getParent())) {
            assertThat(files).containsExactly(zip);
        }
        assertThatThrownBy(() -> directory.exportZip(statistics().resolve("inside.zip")))
            .hasMessageContaining("inside");
    }

    @Test
    void deletesEverythingButTheDirectory() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        directory.save(SessionFormatTest.sample());
        copyV1File();
        assertThat(directory.deleteAll()).isEqualTo(3);
        try (Stream<Path> files = Files.list(statistics())) {
            assertThat(files).isEmpty();
        }
        assertThat(directory.list()).isEmpty();
        assertThat(new StatsDirectory(temp.resolve("none")).deleteAll()).isZero();
    }

    /** A save queued while a long read runs is written at close, and the read is interrupted. */
    @Test
    void aSaveSubmittedBehindASlowReadIsWrittenAtClose() throws Exception {
        StatsService service = new StatsService(new StatsDirectory(statistics()));
        java.util.concurrent.CountDownLatch reading = new java.util.concurrent.CountDownLatch(1);
        var slowRead = service.submit(() -> {
            reading.countDown();
            Thread.sleep(TimeUnit.MINUTES.toMillis(5));
            return "never";
        });
        assertThat(reading.await(10, TimeUnit.SECONDS)).isTrue();
        var saved = service.save(SessionFormatTest.sample());
        var queuedRead = service.list();

        long start = System.nanoTime();
        service.close();

        assertThat(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start)).isLessThan(20);
        assertThat(saved).isCompleted();
        assertThat(saved.get()).exists();
        assertThat(slowRead).isCancelled();
        assertThat(queuedRead).isCancelled();
    }

    @Test
    void cancelledReadsLeaveTheServiceUsable() throws Exception {
        try (StatsService service = new StatsService(new StatsDirectory(statistics()))) {
            java.util.concurrent.CountDownLatch reading = new java.util.concurrent.CountDownLatch(1);
            var slowRead = service.submit(() -> {
                reading.countDown();
                Thread.sleep(TimeUnit.MINUTES.toMillis(5));
                return "never";
            });
            assertThat(reading.await(10, TimeUnit.SECONDS)).isTrue();

            service.cancelReads();

            assertThat(slowRead).isCancelled();
            assertThat(service.list().get(10, TimeUnit.SECONDS)).isEmpty();
        }
    }

    @Test
    void theServiceRunsEverythingInOrderOffTheCallingThread() throws Exception {
        StatsService service = new StatsService(new StatsDirectory(statistics()));
        Path saved = service.save(SessionFormatTest.sample()).get(10, TimeUnit.SECONDS);
        assertThat(service.list().get(10, TimeUnit.SECONDS)).extracting(StatsDirectory.StoredSession::file)
            .containsExactly(saved);
        assertThat(service.load(saved).get(10, TimeUnit.SECONDS).trace().size()).isEqualTo(3);
        assertThat(service.submit(() -> Thread.currentThread().getName()).get(10, TimeUnit.SECONDS))
            .isEqualTo("gazeplay-statistics");
        assertThat(service.deleteAll().get(10, TimeUnit.SECONDS)).isEqualTo(1);
        service.close();
        assertThat(service.list()).isCompletedExceptionally();
    }
}
