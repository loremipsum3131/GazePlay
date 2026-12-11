package net.gazeplay.core.stats;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class SessionFormatTest {

    static final OffsetDateTime START = OffsetDateTime.of(2026, 12, 11, 14, 3, 5, 120_000_000, ZoneOffset.ofHours(1));

    static SessionRecord sample() {
        GazeTrace trace = new GazeTrace();
        trace.add(0, 0.5, 0.49994, GazeChannel.GAZE);
        trace.add(33, 0.50123, 0.5, GazeChannel.GAZE);
        trace.add(40, 0.1, 0.2, GazeChannel.MOUSE);
        return new SessionRecord(2, "bubbles", "ColoredBubbles", "COLOR", 42, START, START.plusSeconds(125),
            1280, 740, 12, 20, 1, List.of(1250L, 830L), trace);
    }

    static String write(SessionRecord record) throws IOException {
        StringWriter out = new StringWriter();
        SessionFormat.write(record, out);
        return out.toString();
    }

    @Test
    void writesTheVersionedFormat() throws IOException {
        String json = write(sample());
        assertThat(json).startsWith("{\"format\":\"gazeplay-stats\",\"version\":2,"
            + "\"game\":{\"id\":\"bubbles\",\"legacyName\":\"ColoredBubbles\",\"variant\":\"COLOR\",\"seed\":42},"
            + "\"start\":\"2026-12-11T14:03:05.12+01:00\",\"end\":\"2026-12-11T14:05:10.12+01:00\"");
        assertThat(json).contains("\"results\":{\"goalsReached\":12,\"goalsToReach\":20,\"mistakes\":1,"
            + "\"durationsBetweenGoals\":[1250,830]}");
        assertThat(json).endsWith("\"points\":[[0,0.5,0.4999,\"gaze\"],[33,0.5012,0.5,\"gaze\"],[40,0.1,0.2,\"mouse\"]]}");
    }

    @Test
    void readsBackWhatItWrites() throws IOException {
        SessionRecord read = SessionFormat.read(new StringReader(write(sample())), 1_000_000, true);
        assertThat(read.formatVersion()).isEqualTo(2);
        assertThat(read.gameId()).isEqualTo("bubbles");
        assertThat(read.legacyName()).isEqualTo("ColoredBubbles");
        assertThat(read.variant()).isEqualTo("COLOR");
        assertThat(read.seed()).isEqualTo(42);
        assertThat(read.start()).isEqualTo(START);
        assertThat(read.duration()).hasSeconds(125);
        assertThat(read.areaWidth()).isEqualTo(1280);
        assertThat(read.goalsReached()).isEqualTo(12);
        assertThat(read.goalsToReach()).isEqualTo(20);
        assertThat(read.mistakes()).isEqualTo(1);
        assertThat(read.durationsBetweenGoals()).containsExactly(1250L, 830L);
        assertThat(read.trace().size()).isEqualTo(3);
        assertThat(read.trace().time(1)).isEqualTo(33);
        assertThat(read.trace().x(1)).isCloseTo(0.5012, within(1e-6));
        assertThat(read.trace().channel(2)).isEqualTo(GazeChannel.MOUSE);
        assertThat(read.trace().truncated()).isFalse();
    }

    @Test
    void aSummaryDoesNotKeepThePositions() throws IOException {
        SessionRecord summary = SessionFormat.read(new StringReader(write(sample())), 1_000_000, false);
        assertThat(summary.trace().size()).isZero();
        assertThat(summary.goalsReached()).isEqualTo(12);
    }

    @Test
    void readsAV1ReplayDataFile() throws IOException {
        SessionRecord v1 = readV1(true);
        assertThat(v1.formatVersion()).isEqualTo(1);
        assertThat(v1.gameId()).isEmpty();
        assertThat(v1.legacyName()).isEqualTo("Creampie");
        assertThat(v1.gameName()).isEqualTo("Creampie");
        assertThat(v1.variant()).isEqualTo("DYNAMIC");
        assertThat(v1.seed()).isEqualTo(8472910345L);
        assertThat(v1.start().toInstant()).isEqualTo(Instant.ofEpochMilli(1709630130012L));
        assertThat(v1.duration().toMillis()).isEqualTo(60_500);
        assertThat(v1.goalsReached()).isEqualTo(3);
        assertThat(v1.goalsToReach()).isEqualTo(4);
        assertThat(v1.mistakes()).isEqualTo(1);
        assertThat(v1.durationsBetweenGoals()).containsExactly(1500L, 1200L, 1500L);
        assertThat(v1.areaWidth()).isCloseTo(1.7778, within(1e-3));
        assertThat(v1.areaHeight()).isEqualTo(1);
        // Sub-sampled to 30 Hz per channel, outside the area dropped, a point without "event" is a gaze point,
        // ordered by time.
        GazeTrace trace = v1.trace();
        assertThat(trace.size()).isEqualTo(4);
        assertThat(List.of(trace.time(0), trace.time(1), trace.time(2), trace.time(3))).containsExactly(0L, 15L, 40L, 100L);
        assertThat(trace.channel(1)).isEqualTo(GazeChannel.MOUSE);
        assertThat(trace.channel(3)).isEqualTo(GazeChannel.GAZE);
    }

    @Test
    void readsAV1SummaryAndAV1FileWithoutOptionalFields() throws IOException {
        assertThat(readV1(false).trace().size()).isZero();
        SessionRecord old = SessionFormat.read(new StringReader(
            "{\"gameSeed\":1,\"gameName\":\"Ninja\",\"gameStartedTime\":1709630130000,"
                + "\"coordinatesAndTimeStamp\":[{\"X\":0.2,\"Y\":0.3,\"time\":5}]}"), 10_000, true);
        assertThat(old.variant()).isEmpty();
        assertThat(old.mistakes()).isZero();
        assertThat(old.duration()).isZero();
        assertThat(old.trace().size()).isEqualTo(1);
    }

    private static SessionRecord readV1(boolean withPoints) throws IOException {
        try (Reader in = new InputStreamReader(Objects.requireNonNull(
            SessionFormatTest.class.getResourceAsStream("2024-03-05-10-15-30-replayData.json")), StandardCharsets.UTF_8)) {
            return SessionFormat.read(in, 1_000_000, withPoints);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "[]",
        "{}",
        "{\"format\":\"other\",\"version\":2}",
        "{\"format\":\"gazeplay-stats\",\"version\":3,\"game\":{\"id\":\"a\"},\"start\":\"2026-12-11T14:03:05+01:00\"}",
        "{\"format\":\"gazeplay-stats\",\"version\":2,\"game\":{\"id\":\"a\"},\"start\":\"yesterday\","
            + "\"area\":{},\"results\":{}}",
        "{\"format\":\"gazeplay-stats\",\"version\":2,\"game\":{},\"start\":\"2026-12-11T14:03:05+01:00\","
            + "\"area\":{},\"results\":{}}",
        "{\"format\":\"gazeplay-stats\",\"version\":2,\"game\":{\"id\":\"a\"},\"start\":\"2026-12-11T14:03:05+01:00\","
            + "\"area\":{},\"results\":{\"goalsReached\":-1}}",
        "{\"format\":\"gazeplay-stats\",\"version\":2,\"game\":{\"id\":\"a\"},\"start\":\"2026-12-11T14:03:05+01:00\","
            + "\"area\":{},\"results\":{},\"points\":[[0,0.5,0.5,\"nose\"]]}",
        "{\"format\":\"gazeplay-stats\",\"version\":2,\"game\":{\"id\":\"a\"},\"start\":\"2026-12-11T14:03:05+01:00\","
            + "\"area\":{},\"results\":{},\"points\":[[0,0.5]]}",
        "{\"gameName\":\"Ninja\"}",
        "{\"gameName\":42,\"gameStartedTime\":1}",
        "{\"gameName\":\"Ninja\",\"gameStartedTime\":1,\"coordinatesAndTimeStamp\":[{\"X\":\"a\"}]}",
        "{\"gameName\":\"Ninja\",\"gameStartedTime\":1,\"roundsDurationReport\":{\"durationBetweenGoals\":[-5]}}",
    })
    void invalidFilesAreRejected(String json) {
        assertThatThrownBy(() -> SessionFormat.read(new StringReader(json), 10_000, true))
            .isInstanceOf(MalformedJsonException.class);
    }

    @Test
    void truncatedFilesAreRejected() throws IOException {
        String json = write(sample());
        for (int length = 0; length < json.length(); length += 7) {
            String truncated = json.substring(0, length);
            assertThatThrownBy(() -> SessionFormat.read(new StringReader(truncated), 1_000_000, true))
                .as("cut at %d", length).isInstanceOf(MalformedJsonException.class);
        }
    }

    @Test
    void positionsOutsideTheAreaAreDroppedOnReading() throws IOException {
        String json = write(sample()).replace("[40,0.1,0.2,\"mouse\"]", "[40,1.7,0.2,\"mouse\"]");
        assertThat(SessionFormat.read(new StringReader(json), 1_000_000, true).trace().size()).isEqualTo(2);
    }
}
