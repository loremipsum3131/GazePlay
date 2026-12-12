package net.gazeplay.games.gazeplayeval.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small JSON reader (RFC 8259) for the evaluation files ({@code config.json}; v1 read them with Gson). Objects
 * become {@link Map}s (in file order), arrays {@link List}s, strings {@link String}s, numbers {@link JsonNumber}s
 * (their text kept as written, as Gson's {@code getAsString} gives it), {@code true}/{@code false} {@link Boolean}s
 * and {@code null} {@code null}. Strict: anything else is a {@link JsonException} giving the line and column, never
 * another exception. Nesting is limited to {@link #MAX_DEPTH} levels.
 */
public final class JsonReader {

    /** Deepest nesting of arrays and objects accepted. */
    public static final int MAX_DEPTH = 64;

    private final String text;
    private int position;
    private int depth;

    private JsonReader(String text) {
        this.text = text;
    }

    /** A JSON number, as written in the file. */
    public record JsonNumber(String text) {

        @Override
        public String toString() {
            return text;
        }
    }

    /** Invalid JSON; the message says where. */
    public static final class JsonException extends Exception {

        private static final long serialVersionUID = 1L;

        JsonException(String message) {
            super(message);
        }
    }

    /**
     * The value of the JSON document {@code text}.
     *
     * @throws JsonException when {@code text} is not one valid JSON value
     */
    public static Object parse(String text) throws JsonException {
        JsonReader reader = new JsonReader(text);
        reader.skipSpaces();
        Object value = reader.value();
        reader.skipSpaces();
        if (reader.position < text.length()) {
            throw reader.error("unexpected text after the end of the document");
        }
        return value;
    }

    private Object value() throws JsonException {
        if (position >= text.length()) {
            throw error("unexpected end of the document");
        }
        char c = text.charAt(position);
        return switch (c) {
            case '{' -> object();
            case '[' -> array();
            case '"' -> string();
            case 't' -> literal("true", true);
            case 'f' -> literal("false", false);
            case 'n' -> literal("null", null);
            default -> {
                if (c == '-' || (c >= '0' && c <= '9')) {
                    yield number();
                }
                throw error("unexpected character '" + c + "'");
            }
        };
    }

    private Map<String, Object> object() throws JsonException {
        enter();
        position++;
        Map<String, Object> members = new LinkedHashMap<>();
        skipSpaces();
        if (peek() == '}') {
            position++;
            depth--;
            return Collections.unmodifiableMap(members);
        }
        while (true) {
            skipSpaces();
            if (peek() != '"') {
                throw error("a member name (between quotes) is expected");
            }
            String name = string();
            skipSpaces();
            expect(':');
            skipSpaces();
            members.put(name, value());
            skipSpaces();
            char c = peek();
            position++;
            if (c == '}') {
                depth--;
                return Collections.unmodifiableMap(members);
            }
            if (c != ',') {
                position--;
                throw error("',' or '}' is expected");
            }
        }
    }

    private List<Object> array() throws JsonException {
        enter();
        position++;
        List<Object> elements = new ArrayList<>();
        skipSpaces();
        if (peek() == ']') {
            position++;
            depth--;
            return Collections.unmodifiableList(elements);
        }
        while (true) {
            skipSpaces();
            elements.add(value());
            skipSpaces();
            char c = peek();
            position++;
            if (c == ']') {
                depth--;
                return Collections.unmodifiableList(elements);
            }
            if (c != ',') {
                position--;
                throw error("',' or ']' is expected");
            }
        }
    }

    private void enter() throws JsonException {
        if (++depth > MAX_DEPTH) {
            throw error("too deeply nested");
        }
    }

    private String string() throws JsonException {
        position++;
        StringBuilder result = new StringBuilder();
        while (true) {
            if (position >= text.length()) {
                throw error("unterminated string");
            }
            char c = text.charAt(position++);
            if (c == '"') {
                return result.toString();
            }
            if (c < 0x20) {
                position--;
                throw error("control character in a string");
            }
            if (c != '\\') {
                result.append(c);
                continue;
            }
            if (position >= text.length()) {
                throw error("unterminated string");
            }
            char escaped = text.charAt(position++);
            switch (escaped) {
                case '"', '\\', '/' -> result.append(escaped);
                case 'b' -> result.append('\b');
                case 'f' -> result.append('\f');
                case 'n' -> result.append('\n');
                case 'r' -> result.append('\r');
                case 't' -> result.append('\t');
                case 'u' -> {
                    if (position + 4 > text.length()) {
                        throw error("incomplete \\u escape");
                    }
                    int code = 0;
                    for (int i = 0; i < 4; i++) {
                        int digit = Character.digit(text.charAt(position + i), 16);
                        if (digit < 0) {
                            throw error("invalid \\u escape");
                        }
                        code = code * 16 + digit;
                    }
                    position += 4;
                    result.append((char) code);
                }
                default -> {
                    position--;
                    throw error("invalid escape '\\" + escaped + "'");
                }
            }
        }
    }

    private JsonNumber number() throws JsonException {
        int start = position;
        if (peek() == '-') {
            position++;
        }
        if (peek() == '0') {
            position++;
        } else if (isDigit(peek())) {
            digits();
        } else {
            throw error("invalid number");
        }
        if (peek() == '.') {
            position++;
            if (!isDigit(peek())) {
                throw error("invalid number");
            }
            digits();
        }
        if (peek() == 'e' || peek() == 'E') {
            position++;
            if (peek() == '+' || peek() == '-') {
                position++;
            }
            if (!isDigit(peek())) {
                throw error("invalid number");
            }
            digits();
        }
        return new JsonNumber(text.substring(start, position));
    }

    private void digits() {
        while (isDigit(peek())) {
            position++;
        }
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private Object literal(String word, Object value) throws JsonException {
        if (!text.startsWith(word, position)) {
            throw error("unexpected word");
        }
        position += word.length();
        return value;
    }

    private void expect(char c) throws JsonException {
        if (peek() != c) {
            throw error("'" + c + "' is expected");
        }
        position++;
    }

    /** The current character, or 0 at the end. */
    private char peek() {
        return position < text.length() ? text.charAt(position) : 0;
    }

    private void skipSpaces() {
        while (position < text.length()) {
            char c = text.charAt(position);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r') {
                return;
            }
            position++;
        }
    }

    private JsonException error(String what) {
        int line = 1;
        int column = 1;
        for (int i = 0; i < Math.min(position, text.length()); i++) {
            if (text.charAt(i) == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
        }
        return new JsonException("invalid JSON, line " + line + ", column " + column + ": " + what);
    }
}
