package net.gazeplay.core.stats;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** ADR-0012: summary-only sessions and the purge of old v2 sessions. */
class StatsPrivacyTest {

    @TempDir
    Path temp;

    private Path statistics() {
        return temp.resolve("GazePlay").resolve("statistics");
    }

    private static SessionRecord summaryOnly() {
        SessionRecord sample = SessionFormatTest.sample();
        return new SessionRecord(2, sample.gameId(), sample.legacyName(), sample.variant(), sample.seed(),
            sample.start(), sample.end(), sample.areaWidth(), sample.areaHeight(), sample.goalsReached(),
            sample.goalsToReach(), sample.mistakes(), sample.durationsBetweenGoals(), GazeTrace.notRecorded());
    }

    /** A v2 game started at {@code start} (local time), with positions. */
    private static SessionRecord startedAt(LocalDateTime start) {
        SessionRecord sample = SessionFormatTest.sample();
        OffsetDateTime at = start.atZone(ZoneId.systemDefault()).toOffsetDateTime();
        return new SessionRecord(2, sample.gameId(), sample.legacyName(), "", 1, at, at.plusMinutes(1), 100, 100,
            1, 1, 0, List.of(), sample.trace());
    }

    @Test
    void policyDefaultsAreThoseOfV1() {
        assertThat(StatsPolicy.DEFAULT.recording()).isEqualTo(StatsPolicy.Recording.FULL);
        assertThat(StatsPolicy.DEFAULT.retentionDays()).isZero();
        assertThat(StatsPolicy.DEFAULT.purges()).isFalse();
        assertThat(new StatsPolicy(StatsPolicy.Recording.NONE, 30).purges()).isTrue();
        assertThatThrownBy(() -> new StatsPolicy(StatsPolicy.Recording.FULL, -1))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
        "full, FULL", "summary, SUMMARY", "none, NONE", " Summary , SUMMARY", "NONE, NONE",
        "null, FULL", "'', FULL", "nothing, FULL"})
    void parsesTheRecordingSetting(String value, StatsPolicy.Recording expected) {
        assertThat(StatsPolicy.Recording.parse(value)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
        "0, 0", "30, 30", " 90 , 90", "365, 365", "45, 45", "3650, 3650",
        "3651, 0", "-30, 0", "thirty, 0", "'', 0", "null, 0", "1e3, 0"})
    void parsesTheRetentionSettingAndNeverDeletesOnAMalformedValue(String value, int expected) {
        assertThat(StatsPolicy.parseRetentionDays(value)).isEqualTo(expected);
    }

    @Test
    void aSummaryOnlySessionIsWrittenWithoutPositions() throws IOException {
        String json = SessionFormatTest.write(summaryOnly());
        assertThat(json).doesNotContain("\"points\"", "\"samples\"");
        assertThat(json).endsWith("\"results\":{\"goalsReached\":12,\"goalsToReach\":20,\"mistakes\":1,"
            + "\"durationsBetweenGoals\":[1250,830]}}");
        for (boolean withPoints : new boolean[] {true, false}) {
            SessionRecord read = SessionFormat.read(new StringReader(json), 1_000_000, withPoints);
            assertThat(read.trace().recorded()).isFalse();
            assertThat(read.trace().size()).isZero();
            assertThat(read.goalsReached()).isEqualTo(12);
            assertThat(read.durationsBetweenGoals()).containsExactly(1250L, 830L);
        }
    }

    @Test
    void aFullSessionStaysRecordedEvenWithoutAnyPosition() throws IOException {
        SessionRecord sample = SessionFormatTest.sample();
        SessionRecord empty = new SessionRecord(2, "bubbles", "", "", 1, sample.start(), sample.end(), 0, 0, 0, 0, 0,
            List.of(), new GazeTrace());
        String json = SessionFormatTest.write(empty);
        assertThat(json).contains("\"points\":[]");
        assertThat(SessionFormat.read(new StringReader(json), 1_000_000, true).trace().recorded()).isTrue();
        assertThat(SessionFormat.read(new StringReader(json), 1_000_000, false).trace().recorded()).isTrue();
        assertThat(SessionFormat.read(new StringReader(SessionFormatTest.write(sample)), 1_000_000, true)
            .trace().recorded()).isTrue();
    }

    @Test
    void anUnrecordedTraceTakesNoPosition() {
        GazeTrace trace = GazeTrace.notRecorded();
        assertThatThrownBy(() -> trace.add(0, 0.5, 0.5, GazeChannel.GAZE)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aSummaryOnlySessionIsSavedListedAndLoaded() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        Path file = directory.save(summaryOnly());
        assertThat(Files.readString(file, StandardCharsets.UTF_8)).doesNotContain("points");
        assertThat(directory.list()).singleElement()
            .satisfies(stored -> assertThat(stored.summary().trace().recorded()).isFalse());
        assertThat(directory.load(file).trace().recorded()).isFalse();
    }

    @Test
    void theSessionStartIsReadFromTheFileName() {
        Instant expected = LocalDateTime.of(2026, 1, 2, 3, 4, 5).atZone(ZoneId.systemDefault()).toInstant();
        assertThat(StatsDirectory.sessionStart("2026-01-02-03-04-05-session.json")).contains(expected);
        assertThat(StatsDirectory.sessionStart("2026-01-02-03-04-05-12-session.json")).contains(expected);
        assertThat(StatsDirectory.sessionStart("2026-01-02-03-04-05-replayData.json")).isEmpty();
        assertThat(StatsDirectory.sessionStart("2026-13-02-03-04-05-session.json")).isEmpty();
        assertThat(StatsDirectory.sessionStart("notes-session.json")).isEmpty();
    }

    @Test
    void thePurgeDeletesOldV2SessionsOnlyAndTheFoldersItEmptied() throws IOException {
        StatsDirectory directory = new StatsDirectory(statistics());
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 12, 0);
        Path old = directory.save(startedAt(now.minusDays(100)));
        Path oldSameDay = directory.save(startedAt(now.minusDays(100)));
        Path recent = directory.save(startedAt(now.minusDays(10)));
        // v1 files of an old day: never deleted, even next to an old v2 session.
        Path v1Day = Files.createDirectories(statistics().resolve("creampie").resolve("2024-03-05"));
        Path v1 = Files.writeString(v1Day.resolve("2024-03-05-10-15-30-replayData.json"), "{}");
        Path v1Image = Files.write(v1Day.resolve("2024-03-05-10-15-30-heatmap.png"), new byte[] {1});
        Path v2NextToV1 = Files.writeString(v1Day.resolve("2024-03-05-11-00-00-session.json"), "{}");
        // Files of unknown name, and an empty folder the purge did not empty, stay.
        Path unknown = Files.writeString(old.resolveSibling("notes.txt.session.json"), "x");
        Path emptyDay = Files.createDirectories(statistics().resolve("Ninja").resolve("2020-01-01"));

        Instant cutoff = now.minusDays(90).atZone(ZoneId.systemDefault()).toInstant();
        assertThat(directory.purgeSessionsBefore(cutoff)).isEqualTo(3);

        assertThat(old).doesNotExist();
        assertThat(oldSameDay).doesNotExist();
        assertThat(v2NextToV1).doesNotExist();
        assertThat(recent).exists();
        assertThat(v1).exists();
        assertThat(v1Image).exists();
        assertThat(unknown).exists();
        assertThat(emptyDay).isDirectory();
        assertThat(old.getParent()).as("kept: a file of unknown name is in it").isDirectory();

        Files.delete(unknown);
        assertThat(directory.purgeSessionsBefore(now.plusDays(1).atZone(ZoneId.systemDefault()).toInstant()))
            .isEqualTo(1);
        assertThat(recent).doesNotExist();
        assertThat(recent.getParent()).as("day folder emptied by the purge").doesNotExist();
        assertThat(old.getParent()).as("emptied by the user, not by the purge").isDirectory();
        assertThat(v1).exists();
    }

    @Test
    void thePurgeNeverFollowsLinks() throws IOException {
        Path secret = Files.createDirectories(temp.resolve("secret").resolve("2020-01-01"));
        Path outside = Files.writeString(secret.resolve("2020-01-01-10-00-00-session.json"), "{}");
        Files.createDirectories(statistics().resolve("bubbles"));
        try {
            Files.createSymbolicLink(statistics().resolve("linked"), secret.getParent());
            Files.createSymbolicLink(statistics().resolve("bubbles").resolve("2020-01-02"), secret);
            Path day = Files.createDirectories(statistics().resolve("bubbles").resolve("2020-01-03"));
            Files.createSymbolicLink(day.resolve("2020-01-03-10-00-00-session.json"), outside);
        } catch (UnsupportedOperationException | IOException e) {
            return; // no symbolic links on this system
        }
        StatsDirectory directory = new StatsDirectory(statistics());
        assertThat(directory.purgeSessionsBefore(Instant.now())).isZero();
        assertThat(outside).exists();
        assertThat(statistics().resolve("bubbles/2020-01-03/2020-01-03-10-00-00-session.json"))
            .isSymbolicLink();
    }

    @Test
    void thePurgeRefusesALinkedStatisticsDirectory() throws IOException {
        Path secret = Files.createDirectories(temp.resolve("secret").resolve("bubbles").resolve("2020-01-01"));
        Path outside = Files.writeString(secret.resolve("2020-01-01-10-00-00-session.json"), "{}");
        Files.createDirectories(statistics().getParent());
        try {
            Files.createSymbolicLink(statistics(), temp.resolve("secret"));
        } catch (UnsupportedOperationException | IOException e) {
            return;
        }
        StatsDirectory directory = new StatsDirectory(statistics());
        assertThatThrownBy(() -> directory.purgeSessionsBefore(Instant.now())).isInstanceOf(IOException.class);
        assertThat(outside).exists();
    }

    @Test
    void theServicePurgesOnItsWritingThreadOnlyWithARetention() throws Exception {
        StatsDirectory directory = new StatsDirectory(statistics());
        LocalDateTime now = LocalDateTime.of(2026, 12, 12, 12, 0);
        Instant nowInstant = now.atZone(ZoneId.systemDefault()).toInstant();
        try (StatsService service = new StatsService(directory)) {
            Path old = service.save(startedAt(now.minusDays(31))).get(10, TimeUnit.SECONDS);
            Path recent = service.save(startedAt(now.minusDays(29))).get(10, TimeUnit.SECONDS);

            assertThat(service.purge(StatsPolicy.DEFAULT, nowInstant).get(10, TimeUnit.SECONDS)).isZero();
            assertThat(old).exists();
            assertThat(service.purge(new StatsPolicy(StatsPolicy.Recording.FULL, 30), nowInstant)
                .get(10, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(old).doesNotExist();
            assertThat(recent).exists();
        }
    }
}
