package net.gazeplay.core.stats;

import net.gazeplay.sdk.Report;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Reports of results (ADR-0015): CSV text, files next to the statistics, export, deletion and retention. */
class ReportFilesTest {

    @TempDir
    Path home;

    @Test
    void csvQuotesAndNeutralisesFormulas() {
        String csv = CsvReport.format(List.of(
            List.of("Item", "Answer"),
            List.of("a,b", "say \"hi\""),
            List.of("=HYPERLINK(\"x\")", "+1+2", "-3", "@SUM(A1)", "12.5", ""),
            List.of("line\nbreak")));
        assertThat(csv).startsWith(CsvReport.BOM);
        assertThat(csv.substring(1).split("\r\n", -1)).containsExactly(
            "Item;Answer",
            "\"a,b\";\"say \"\"hi\"\"\"",
            "\"'=HYPERLINK(\"\"x\"\")\";'+1+2;-3;'@SUM(A1);12.5;",
            "\"line\nbreak\"",
            "");
    }

    @Test
    void csvLimits() {
        assertThatThrownBy(() -> CsvReport.format(List.of())).isInstanceOf(IllegalArgumentException.class);
        List<String> nullCell = new ArrayList<>();
        nullCell.add(null);
        assertThatThrownBy(() -> CsvReport.format(List.of(nullCell))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CsvReport.format(List.of(Collections.nCopies(Report.MAX_COLUMNS + 1, "x"))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CsvReport.format(List.of(List.of("x".repeat(Report.MAX_CELL_CHARS + 1)))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CsvReport.format(Collections.nCopies(Report.MAX_ROWS + 1, List.of("x"))))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reportsLieWithTheStatisticsAndFollowTheirExportDeletionAndRetention() throws IOException {
        Path statistics = home.resolve("GazePlay/statistics");
        StatsDirectory directory = new StatsDirectory(statistics);
        OffsetDateTime old = java.time.LocalDateTime.of(2020, 1, 2, 10, 30).atZone(ZoneId.systemDefault())
            .toOffsetDateTime();
        Path first = directory.saveReport("GazePlayEval", "gazeplayeval", old, "a,b\r\n");
        Path second = directory.saveReport("GazePlayEval", "gazeplayeval", old, "c\r\n");
        assertThat(first).isEqualTo(statistics.resolve("GazePlayEval/2020-01-02/2020-01-02-10-30-00-report.csv"));
        assertThat(second.getFileName().toString()).isEqualTo("2020-01-02-10-30-00-1-report.csv");
        assertThat(Files.readString(first, StandardCharsets.UTF_8)).isEqualTo("a,b\r\n");
        // A report is not a session: the statistics screen does not list it.
        assertThat(directory.list()).isEmpty();
        // No plain v1 name: the v2 identifier.
        Path recent = directory.saveReport("", "gazeplayeval", OffsetDateTime.now(ZoneId.systemDefault()), "x\r\n");
        assertThat(recent.getParent().getParent().getFileName().toString()).isEqualTo("gazeplayeval");

        Path zip = home.resolve("export.zip");
        assertThat(directory.exportZip(zip)).isEqualTo(3);

        assertThat(directory.purgeSessionsBefore(Instant.now().minusSeconds(86_400))).isEqualTo(2);
        assertThat(first).doesNotExist();
        assertThat(recent).exists();
        assertThat(directory.deleteAll()).isEqualTo(1);
        try (Stream<Path> left = Files.walk(statistics)) {
            assertThat(left.filter(Files::isRegularFile)).isEmpty();
        }
    }

    @Test
    void reportNamesForTheRetention() {
        assertThat(StatsDirectory.sessionStart("2020-01-02-10-30-00-report.csv")).isPresent();
        assertThat(StatsDirectory.sessionStart("2020-01-02-10-30-00-7-report.csv")).isPresent();
        assertThat(StatsDirectory.sessionStart("2020-01-02-10-30-00-report.csv.bak")).isEmpty();
        assertThat(StatsDirectory.sessionStart("notes-report.csv")).isEmpty();
    }
}
