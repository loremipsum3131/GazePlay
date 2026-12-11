package net.gazeplay.core.stats;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Minimal JSON parser (RFC 8259), limited to what the statistics files need (ADR-0011): objects become
 * {@link Map}s (insertion order kept), arrays {@link List}s, numbers {@link Long} when integral and in range,
 * else {@link Double}, plus {@link String}, {@link Boolean} and {@code null}.
 * <p>
 * Defensive by design, since statistics files may be truncated or edited by hand: input longer than
 * {@code maxChars}, nested deeper than {@link #MAX_DEPTH} or building more than {@link #MAX_VALUES} values is
 * rejected with a {@link MalformedJsonException},
 * as is any syntax error or trailing content. Members of the top-level object named in {@code skippedKeys} are
 * checked but not built, so that a summary of a large file does not keep its gaze samples in memory.
 */
public final class JsonReader {

    /** Receives the elements of a streamed array, one at a time. */
    @FunctionalInterface
    public interface ElementConsumer {
        /** Handles one element; throws {@link MalformedJsonException} when it is not what the format expects. */
        void accept(Object element) throws IOException;
    }

    /** Maximum nesting of objects and arrays. */
    public static final int MAX_DEPTH = 32;
    /**
     * Most values built in one document (elements of a streamed array are counted only while their consumer
     * runs): a 64 MB file of tiny values must not fill the memory with maps and lists.
     */
    public static final int MAX_VALUES = 1_000_000;

    private final Reader in;
    private final long maxChars;
    private final Set<String> skippedKeys;
    private final Map<String, ElementConsumer> streamedKeys;
    /** Members of the top-level object that are built, or null: all but the skipped and streamed ones. */
    private final Set<String> keptKeys;
    /** Values built and still held by the result (streamed elements are released after their consumer). */
    private long built;
    private final StringBuilder text = new StringBuilder();
    private long read;
    private int peeked = -2;
    private int depth;

    private JsonReader(Reader in, long maxChars, Set<String> skippedKeys, Map<String, ElementConsumer> streamedKeys,
                       Set<String> keptKeys) {
        this.in = in;
        this.maxChars = maxChars;
        this.skippedKeys = skippedKeys;
        this.streamedKeys = streamedKeys;
        this.keptKeys = keptKeys;
    }

    /** Parses one JSON document from {@code in}, reading at most {@code maxChars} characters. */
    public static Object parse(Reader in, long maxChars) throws IOException {
        return parse(in, maxChars, Set.of(), Map.of());
    }

    /**
     * Parses one JSON document; the members of the top-level object named in {@code skippedKeys} are validated
     * but left out of the result.
     */
    public static Object parse(Reader in, long maxChars, Set<String> skippedKeys) throws IOException {
        return parse(in, maxChars, skippedKeys, Map.of());
    }

    /**
     * Parses one JSON document; the members of the top-level object named in {@code skippedKeys} are validated
     * but left out of the result, and those named in {@code streamedKeys} whose value is an array are handed to
     * their consumer element by element (and left out of the result), so that a large array of samples never
     * exists in memory as a whole.
     */
    public static Object parse(Reader in, long maxChars, Set<String> skippedKeys,
                               Map<String, ElementConsumer> streamedKeys) throws IOException {
        return parse(new JsonReader(in, maxChars, skippedKeys, streamedKeys, null));
    }

    /**
     * Parses one JSON document, building only the members of the top-level object named in {@code keptKeys}:
     * every other member is validated but left out of the result, whatever its name (a summary of a file that
     * may hold anything).
     */
    public static Object parseKeeping(Reader in, long maxChars, Set<String> keptKeys) throws IOException {
        return parse(new JsonReader(in, maxChars, Set.of(), Map.of(), Set.copyOf(keptKeys)));
    }

    private static Object parse(JsonReader reader) throws IOException {
        Object value = reader.value(true);
        reader.skipWhitespace();
        if (reader.peek() != -1) {
            throw reader.error("trailing content");
        }
        return value;
    }

    /** Parses a JSON document held in a string (tests, small documents). */
    public static Object parse(String json) throws IOException {
        return parse(new java.io.StringReader(json), json.length());
    }

    private int peek() throws IOException {
        if (peeked == -2) {
            peeked = in.read();
            if (peeked != -1 && ++read > maxChars) {
                throw new MalformedJsonException("document longer than " + maxChars + " characters");
            }
        }
        return peeked;
    }

    private int next() throws IOException {
        int c = peek();
        peeked = -2;
        return c;
    }

    private void expect(char expected) throws IOException {
        int c = next();
        if (c != expected) {
            throw error("expected '" + expected + "'");
        }
    }

    private MalformedJsonException error(String message) {
        return new MalformedJsonException(message + " at character " + read);
    }

    private void skipWhitespace() throws IOException {
        while (true) {
            int c = peek();
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                next();
            } else {
                return;
            }
        }
    }

    private Object value(boolean build) throws IOException {
        skipWhitespace();
        if (build && ++built > MAX_VALUES) {
            throw error("more than " + MAX_VALUES + " values");
        }
        int c = peek();
        return switch (c) {
            case '{' -> object(build);
            case '[' -> array(build);
            case '"' -> {
                next();
                String s = string();
                yield build ? s : null;
            }
            case 't' -> literal("true", true);
            case 'f' -> literal("false", false);
            case 'n' -> literal("null", null);
            case -1 -> throw error("unexpected end of document");
            default -> {
                if (c == '-' || (c >= '0' && c <= '9')) {
                    yield number();
                }
                throw error("unexpected character '" + (char) c + "'");
            }
        };
    }

    private Object literal(String word, Object value) throws IOException {
        for (int i = 0; i < word.length(); i++) {
            if (next() != word.charAt(i)) {
                throw error("invalid literal");
            }
        }
        return value;
    }

    private void enter() throws MalformedJsonException {
        if (++depth > MAX_DEPTH) {
            throw error("nested deeper than " + MAX_DEPTH);
        }
    }

    private Map<String, Object> object(boolean build) throws IOException {
        enter();
        boolean topLevel = depth == 1;
        next();
        Map<String, Object> members = build ? new LinkedHashMap<>() : null;
        skipWhitespace();
        if (peek() == '}') {
            next();
            depth--;
            return members;
        }
        while (true) {
            skipWhitespace();
            expect('"');
            String key = string();
            skipWhitespace();
            expect(':');
            ElementConsumer stream = topLevel && build ? streamedKeys.get(key) : null;
            skipWhitespace();
            if (stream != null && peek() == '[') {
                streamArray(stream);
            } else {
                boolean keep = build && stream == null && !(topLevel && skippedKeys.contains(key))
                    && !(topLevel && keptKeys != null && !keptKeys.contains(key));
                Object value = value(keep);
                if (keep) {
                    members.put(key, value);
                }
            }
            skipWhitespace();
            int c = next();
            if (c == '}') {
                depth--;
                return members;
            }
            if (c != ',') {
                throw error("expected ',' or '}'");
            }
        }
    }

    private void streamArray(ElementConsumer consumer) throws IOException {
        enter();
        next();
        skipWhitespace();
        if (peek() == ']') {
            next();
            depth--;
            return;
        }
        while (true) {
            long before = built;
            consumer.accept(value(true));
            // The consumer keeps what it needs in its own form: the element itself is released.
            built = before;
            skipWhitespace();
            int c = next();
            if (c == ']') {
                depth--;
                return;
            }
            if (c != ',') {
                throw error("expected ',' or ']'");
            }
        }
    }

    private List<Object> array(boolean build) throws IOException {
        enter();
        next();
        List<Object> items = build ? new ArrayList<>() : null;
        skipWhitespace();
        if (peek() == ']') {
            next();
            depth--;
            return items;
        }
        while (true) {
            Object value = value(build);
            if (build) {
                items.add(value);
            }
            skipWhitespace();
            int c = next();
            if (c == ']') {
                depth--;
                return items;
            }
            if (c != ',') {
                throw error("expected ',' or ']'");
            }
        }
    }

    private String string() throws IOException {
        text.setLength(0);
        while (true) {
            int c = next();
            if (c == -1) {
                throw error("unterminated string");
            }
            if (c == '"') {
                return text.toString();
            }
            if (c < 0x20) {
                throw error("control character in string");
            }
            if (c == '\\') {
                int e = next();
                switch (e) {
                    case '"', '\\', '/' -> text.append((char) e);
                    case 'b' -> text.append('\b');
                    case 'f' -> text.append('\f');
                    case 'n' -> text.append('\n');
                    case 'r' -> text.append('\r');
                    case 't' -> text.append('\t');
                    case 'u' -> {
                        int code = 0;
                        for (int i = 0; i < 4; i++) {
                            int digit = Character.digit(next(), 16);
                            if (digit < 0) {
                                throw error("invalid unicode escape");
                            }
                            code = code * 16 + digit;
                        }
                        text.append((char) code);
                    }
                    default -> throw error("invalid escape");
                }
            } else {
                text.append((char) c);
            }
        }
    }

    private Object number() throws IOException {
        text.setLength(0);
        boolean integral = true;
        if (peek() == '-') {
            text.append((char) next());
        }
        if (peek() == '0') {
            text.append((char) next());
        } else {
            digits();
        }
        if (peek() == '.') {
            integral = false;
            text.append((char) next());
            digits();
        }
        if (peek() == 'e' || peek() == 'E') {
            integral = false;
            text.append((char) next());
            if (peek() == '+' || peek() == '-') {
                text.append((char) next());
            }
            digits();
        }
        String literal = text.toString();
        if (integral && literal.length() <= 18) {
            return Long.parseLong(literal);
        }
        double value = Double.parseDouble(literal);
        if (!Double.isFinite(value)) {
            throw error("number out of range");
        }
        return value;
    }

    private void digits() throws IOException {
        int count = 0;
        while (peek() >= '0' && peek() <= '9') {
            text.append((char) next());
            if (++count > 400) {
                throw error("number too long");
            }
        }
        if (count == 0) {
            throw error("digit expected");
        }
    }
}
