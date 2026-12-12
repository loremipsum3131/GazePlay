package net.gazeplay.core.stats;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads and writes the statistics files (ADR-0011).
 * <p>
 * Written, version 2 ({@code <timestamp>-session.json}, UTF-8):
 * <pre>{@code
 * {"format":"gazeplay-stats","version":2,
 *  "game":{"id":"bubbles","legacyName":"ColoredBubbles","variant":"COLOR","seed":42},
 *  "start":"2026-12-11T14:03:05.120+01:00","end":"2026-12-11T14:05:10.480+01:00",
 *  "area":{"width":1280.0,"height":740.0},
 *  "results":{"goalsReached":12,"goalsToReach":20,"mistakes":1,"durationsBetweenGoals":[1250,830]},
 *  "samples":{"rateHz":30,"truncated":false,"fields":["t","x","y","channel"]},
 *  "points":[[0,0.5,0.4999,"gaze"],[33,0.5012,0.5,"gaze"],[40,0.1,0.2,"mouse"]]}
 * }</pre>
 * {@code t} is in milliseconds since {@code start}, {@code x} and {@code y} in fraction of the game area,
 * {@code channel} is {@code gaze} (eye tracker) or {@code mouse} (pointer). {@code points} comes last and is
 * streamed when read. A game recorded as a summary only ({@code STATS_RECORDING=summary}, ADR-0012) has neither
 * {@code samples} nor {@code points}: it is read with a trace that is not {@linkplain GazeTrace#recorded()
 * recorded}.
 * <p>
 * Read, version 1 ({@code <timestamp>-replayData.json} of GazePlay 1.x, {@code Stats.buildSavedDataJSON}):
 * game name, variant, seed, life cycle, goals, mistakes, durations between goals and
 * {@code coordinatesAndTimeStamp}, sub-sampled to 30 Hz on reading like the v2 recording.
 */
public final class SessionFormat {

    public static final String FORMAT = "gazeplay-stats";
    public static final int VERSION = 2;
    /** Durations between goals kept when reading (more is not a real game). */
    static final int MAX_DURATIONS = 100_000;

    private static final String POINTS = "points";
    private static final String V1_POINTS = "coordinatesAndTimeStamp";
    private static final String V1_FIXATIONS = "fixationSequence";
    /** Top-level members a summary reads (v2, then v1): no other member of a file is built. */
    private static final Set<String> SUMMARY_KEYS = Set.of("format", "version", "game", "start", "end", "area",
        "results", "samples", "gameName", "lifeCycle", "gameStartedTime", "sceneAspectRatio", "roundsDurationReport",
        "gameVariant", "gameSeed", "statsNbGoalsReached", "statsNbGoalsToReach", "statsNbMistakes");

    private SessionFormat() {
    }

    /** Writes {@code record} as a version 2 document. */
    public static void write(SessionRecord record, Writer out) throws IOException {
        JsonWriter json = new JsonWriter(out);
        json.beginObject();
        json.name("format").value(FORMAT);
        json.name("version").value(VERSION);
        json.name("game").beginObject()
            .name("id").value(record.gameId())
            .name("legacyName").value(record.legacyName())
            .name("variant").value(record.variant())
            .name("seed").value(record.seed())
            .endObject();
        json.name("start").value(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(record.start()));
        json.name("end").value(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(record.end()));
        json.name("area").beginObject()
            .name("width").value(record.areaWidth())
            .name("height").value(record.areaHeight())
            .endObject();
        json.name("results").beginObject()
            .name("goalsReached").value(record.goalsReached())
            .name("goalsToReach").value(record.goalsToReach())
            .name("mistakes").value(record.mistakes())
            .name("durationsBetweenGoals").beginArray();
        for (long duration : record.durationsBetweenGoals()) {
            json.value(duration);
        }
        json.endArray().endObject();
        GazeTrace trace = record.trace();
        if (!trace.recorded()) {
            // STATS_RECORDING=summary (ADR-0012): neither samples nor points.
            json.endObject();
            out.flush();
            return;
        }
        json.name("samples").beginObject()
            .name("rateHz").value(TraceRecorder.RATE_HZ)
            .name("truncated").value(trace.truncated())
            .name("fields").beginArray().value("t").value("x").value("y").value("channel").endArray()
            .endObject();
        json.name(POINTS).beginArray();
        for (int i = 0; i < trace.size(); i++) {
            json.beginArray()
                .value(trace.time(i))
                .fraction(trace.x(i))
                .fraction(trace.y(i))
                .value(trace.channel(i).jsonName())
                .endArray();
        }
        json.endArray();
        json.endObject();
        out.flush();
    }

    /**
     * Reads a version 2 or version 1 document.
     *
     * @param maxChars   characters read at most: a longer document is rejected
     * @param withPoints false to read a summary only: positions are checked for syntax but not kept
     * @throws MalformedJsonException if the document is not valid, too large, or in an unknown format
     */
    public static SessionRecord read(Reader in, long maxChars, boolean withPoints) throws IOException {
        GazeTrace v2Points = new GazeTrace();
        TraceRecorder v1Points = new TraceRecorder(0);
        Object document;
        if (withPoints) {
            document = JsonReader.parse(in, maxChars, Set.of(V1_FIXATIONS), Map.of(
                POINTS, element -> v2Point(element, v2Points),
                V1_POINTS, element -> v1Point(element, v1Points)));
        } else {
            document = JsonReader.parseKeeping(in, maxChars, SUMMARY_KEYS);
        }
        v2Points.sortByTime();
        v1Points.trace().sortByTime();
        if (!(document instanceof Map<?, ?> root)) {
            throw new MalformedJsonException("not a JSON object");
        }
        if (root.containsKey("format")) {
            return readV2(root, v2Points);
        }
        if (root.containsKey("gameName")) {
            return readV1(root, v1Points.trace());
        }
        throw new MalformedJsonException("not a GazePlay statistics file");
    }

    private static SessionRecord readV2(Map<?, ?> root, GazeTrace points) throws IOException {
        if (!FORMAT.equals(root.get("format"))) {
            throw new MalformedJsonException("unknown format " + root.get("format"));
        }
        long version = requiredLong(root, "version");
        if (version != VERSION) {
            throw new MalformedJsonException("unsupported version " + version);
        }
        Map<?, ?> game = object(root, "game");
        String id = string(game, "id");
        String legacyName = string(game, "legacyName");
        if (id.isEmpty() && legacyName.isEmpty()) {
            throw new MalformedJsonException("no game");
        }
        OffsetDateTime start = dateTime(root, "start");
        OffsetDateTime end = root.containsKey("end") ? dateTime(root, "end") : start;
        Map<?, ?> area = object(root, "area");
        Map<?, ?> results = object(root, "results");
        if (root.get("samples") instanceof Map<?, ?> samples && Boolean.TRUE.equals(samples.get("truncated"))) {
            points.markTruncated();
        }
        if (!root.containsKey("samples") && !root.containsKey(POINTS)) {
            // Summary only (ADR-0012): no position was recorded, which is not the same as none seen.
            points.markNotRecorded();
        }
        return new SessionRecord(VERSION, id, legacyName, string(game, "variant"), optionalLong(game, "seed"),
            start, end, nonNegative(area, "width"), nonNegative(area, "height"),
            count(results, "goalsReached"), count(results, "goalsToReach"), count(results, "mistakes"),
            durations(results.get("durationsBetweenGoals")), points);
    }

    private static SessionRecord readV1(Map<?, ?> root, GazeTrace points) throws IOException {
        Object name = root.get("gameName");
        if (!(name instanceof String gameName) || gameName.isBlank()) {
            throw new MalformedJsonException("no game name");
        }
        Map<?, ?> lifeCycle = root.get("lifeCycle") instanceof Map<?, ?> map ? map : Map.of();
        long startMillis = lifeCycle.get("startTime") instanceof Long time ? time : optionalLong(root, "gameStartedTime");
        if (startMillis <= 0) {
            throw new MalformedJsonException("no start time");
        }
        long stopMillis = lifeCycle.get("stopTime") instanceof Long time ? time : startMillis;
        double ratio = nonNegative(root, "sceneAspectRatio");
        Map<?, ?> rounds = root.get("roundsDurationReport") instanceof Map<?, ?> map ? map : Map.of();
        return new SessionRecord(1, "", gameName.strip(), string(root, "gameVariant"), optionalLong(root, "gameSeed"),
            epochMillis(startMillis), epochMillis(Math.max(startMillis, stopMillis)), ratio, ratio > 0 ? 1 : 0,
            count(root, "statsNbGoalsReached"), count(root, "statsNbGoalsToReach"), count(root, "statsNbMistakes"),
            durations(rounds.get("durationBetweenGoals")), points);
    }

    private static void v2Point(Object element, GazeTrace points) throws IOException {
        if (!(element instanceof List<?> point) || point.size() != 4 || !(point.get(0) instanceof Long t)
            || !(point.get(1) instanceof Number x) || !(point.get(2) instanceof Number y)
            || !(point.get(3) instanceof String channelName)) {
            throw new MalformedJsonException("invalid point " + element);
        }
        GazeChannel channel = GazeChannel.fromJson(channelName)
            .orElseThrow(() -> new MalformedJsonException("unknown channel " + channelName));
        double px = x.doubleValue();
        double py = y.doubleValue();
        if (t >= 0 && t <= Integer.MAX_VALUE && px >= 0 && px <= 1 && py >= 0 && py <= 1) {
            points.add(t, px, py, channel);
        }
    }

    private static void v1Point(Object element, TraceRecorder points) throws IOException {
        if (!(element instanceof Map<?, ?> point) || !(point.get("X") instanceof Number x)
            || !(point.get("Y") instanceof Number y) || !(point.get("time") instanceof Number time)) {
            throw new MalformedJsonException("invalid v1 coordinate " + element);
        }
        // Files written before the "event" field only recorded the gaze.
        GazeChannel channel = point.get("event") instanceof String event
            ? GazeChannel.fromJson(event).orElse(GazeChannel.GAZE) : GazeChannel.GAZE;
        points.acceptMillis(channel, time.longValue(), x.doubleValue(), y.doubleValue());
    }

    private static OffsetDateTime epochMillis(long millis) throws MalformedJsonException {
        try {
            return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toOffsetDateTime();
        } catch (DateTimeException e) {
            throw new MalformedJsonException("invalid time " + millis);
        }
    }

    private static Map<?, ?> object(Map<?, ?> map, String key) throws MalformedJsonException {
        if (map.get(key) instanceof Map<?, ?> value) {
            return value;
        }
        throw new MalformedJsonException("missing object " + key);
    }

    private static String string(Map<?, ?> map, String key) throws MalformedJsonException {
        Object value = map.get(key);
        if (value == null) {
            return "";
        }
        if (value instanceof String s) {
            return s.length() > 200 ? s.substring(0, 200) : s;
        }
        throw new MalformedJsonException(key + " is not a string");
    }

    private static long requiredLong(Map<?, ?> map, String key) throws MalformedJsonException {
        if (map.get(key) instanceof Long value) {
            return value;
        }
        throw new MalformedJsonException(key + " is not an integer");
    }

    private static long optionalLong(Map<?, ?> map, String key) throws MalformedJsonException {
        return map.get(key) == null ? 0 : requiredLong(map, key);
    }

    private static int count(Map<?, ?> map, String key) throws MalformedJsonException {
        long value = optionalLong(map, key);
        if (value < 0 || value > Integer.MAX_VALUE) {
            throw new MalformedJsonException(key + " out of range: " + value);
        }
        return (int) value;
    }

    private static double nonNegative(Map<?, ?> map, String key) {
        return map.get(key) instanceof Number n && n.doubleValue() >= 0 ? n.doubleValue() : 0;
    }

    private static OffsetDateTime dateTime(Map<?, ?> map, String key) throws MalformedJsonException {
        if (map.get(key) instanceof String text) {
            try {
                return OffsetDateTime.parse(text, DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            } catch (DateTimeException e) {
                throw new MalformedJsonException(key + " is not a date: " + text);
            }
        }
        throw new MalformedJsonException("missing date " + key);
    }

    private static List<Long> durations(Object value) throws MalformedJsonException {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> items)) {
            throw new MalformedJsonException("durations are not an array");
        }
        List<Long> durations = new ArrayList<>(Math.min(items.size(), MAX_DURATIONS));
        for (Object item : items) {
            if (durations.size() == MAX_DURATIONS) {
                break;
            }
            if (!(item instanceof Long duration) || duration < 0) {
                throw new MalformedJsonException("invalid duration " + item);
            }
            durations.add(duration);
        }
        return durations;
    }
}
