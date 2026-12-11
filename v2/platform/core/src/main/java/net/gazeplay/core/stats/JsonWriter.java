package net.gazeplay.core.stats;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Minimal streaming JSON writer for the statistics files (ADR-0011): compact output, strings escaped per
 * RFC 8259, non-finite numbers refused. Callers write members in order; misuse (a value without a name in an
 * object, unbalanced ends) fails fast with {@link IllegalStateException}.
 */
public final class JsonWriter {

    private final Writer out;
    /** One entry per open container: true for an object. */
    private final Deque<Boolean> containers = new ArrayDeque<>();
    /** Whether the current container already holds a value (a comma is needed before the next one). */
    private final Deque<Boolean> filled = new ArrayDeque<>();
    private boolean nameWritten;

    public JsonWriter(Writer out) {
        this.out = out;
    }

    public JsonWriter beginObject() throws IOException {
        beforeValue();
        out.write('{');
        containers.push(true);
        filled.push(false);
        return this;
    }

    public JsonWriter endObject() throws IOException {
        end(true);
        out.write('}');
        return this;
    }

    public JsonWriter beginArray() throws IOException {
        beforeValue();
        out.write('[');
        containers.push(false);
        filled.push(false);
        return this;
    }

    public JsonWriter endArray() throws IOException {
        end(false);
        out.write(']');
        return this;
    }

    /** Writes the name of the next object member. */
    public JsonWriter name(String name) throws IOException {
        if (containers.isEmpty() || !containers.peek() || nameWritten) {
            throw new IllegalStateException("A name is only allowed in an object, before a value");
        }
        comma();
        string(name);
        out.write(':');
        nameWritten = true;
        return this;
    }

    public JsonWriter value(String value) throws IOException {
        beforeValue();
        if (value == null) {
            out.write("null");
        } else {
            string(value);
        }
        return this;
    }

    public JsonWriter value(long value) throws IOException {
        beforeValue();
        out.write(Long.toString(value));
        return this;
    }

    public JsonWriter value(boolean value) throws IOException {
        beforeValue();
        out.write(value ? "true" : "false");
        return this;
    }

    public JsonWriter value(double value) throws IOException {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("JSON has no " + value);
        }
        beforeValue();
        out.write(Double.toString(value));
        return this;
    }

    /** Writes {@code value} rounded to 4 decimals (fractions of the game area: 0.4 px on a 4K screen). */
    public JsonWriter fraction(double value) throws IOException {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("JSON has no " + value);
        }
        beforeValue();
        long tenThousandths = Math.round(value * 10_000);
        if (tenThousandths < 0) {
            out.write('-');
            tenThousandths = -tenThousandths;
        }
        out.write(Long.toString(tenThousandths / 10_000));
        long decimals = tenThousandths % 10_000;
        if (decimals != 0) {
            String digits = Long.toString(10_000 + decimals).substring(1);
            int length = digits.length();
            while (digits.charAt(length - 1) == '0') {
                length--;
            }
            out.write('.');
            out.write(digits, 0, length);
        }
        return this;
    }

    private void beforeValue() throws IOException {
        if (!containers.isEmpty()) {
            if (containers.peek()) {
                if (!nameWritten) {
                    throw new IllegalStateException("A member of an object needs a name");
                }
                nameWritten = false;
            } else {
                comma();
            }
        }
    }

    private void comma() throws IOException {
        if (filled.peek()) {
            out.write(',');
        } else {
            filled.pop();
            filled.push(true);
        }
    }

    private void end(boolean object) {
        if (containers.isEmpty() || containers.peek() != object || nameWritten) {
            throw new IllegalStateException("Unbalanced JSON " + (object ? "object" : "array"));
        }
        containers.pop();
        filled.pop();
    }

    private void string(String s) throws IOException {
        out.write('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.write("\\\"");
                case '\\' -> out.write("\\\\");
                case '\n' -> out.write("\\n");
                case '\r' -> out.write("\\r");
                case '\t' -> out.write("\\t");
                default -> {
                    if (c < 0x20 || c == ' ' || c == ' ') {
                        out.write(String.format(java.util.Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        out.write(c);
                    }
                }
            }
        }
        out.write('"');
    }
}
