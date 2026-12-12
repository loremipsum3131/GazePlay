package net.gazeplay.games.gazeplayeval.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonReaderTest {

    @Test
    @SuppressWarnings("unchecked")
    void readsObjectsArraysAndScalarsInOrder() throws Exception {
        Object value = JsonReader.parse(" {\"b\": [1, -2.5e3, \"x\", true, false, null], \"a\": {}, \"c\": []}\n");

        assertThat(value).isInstanceOf(Map.class);
        Map<String, Object> object = (Map<String, Object>) value;
        assertThat(object.keySet()).containsExactly("b", "a", "c");
        assertThat((List<Object>) object.get("b")).containsExactly(new JsonReader.JsonNumber("1"),
            new JsonReader.JsonNumber("-2.5e3"), "x", true, false, null);
        assertThat((Map<?, ?>) object.get("a")).isEmpty();
        assertThat((List<?>) object.get("c")).isEmpty();
    }

    @Test
    void keepsNumbersAsWritten() throws Exception {
        assertThat(JsonReader.parse("0.10").toString()).isEqualTo("0.10");
    }

    @Test
    void decodesEscapesAndAccents() throws Exception {
        assertThat(JsonReader.parse("\"\\\"\\\\\\/\\b\\f\\n\\r\\t\\u00e9 évaluation\""))
            .isEqualTo("\"\\/\b\f\n\r\té évaluation");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "[1,]", "{\"a\" 1}", "{a: 1}", "'x'", "01", "1.", "-", "tru", "\"\\x\"",
        "\"\\u12\"", "\"line\nbreak\"", "[1] 2", "{\"a\":1,}", "\"unterminated", "NaN", "// comment\n{}"})
    void rejectsInvalidDocumentsWithAClearMessage(String text) {
        assertThatThrownBy(() -> JsonReader.parse(text))
            .isInstanceOf(JsonReader.JsonException.class)
            .hasMessageStartingWith("invalid JSON, line ");
    }

    @Test
    void saysWhereTheErrorIs() {
        assertThatThrownBy(() -> JsonReader.parse("{\n  \"a\": [1,\n  2 3]\n}"))
            .hasMessage("invalid JSON, line 3, column 5: ',' or ']' is expected");
    }

    @Test
    void refusesTooDeepNestingWithoutOverflowingTheStack() {
        char[] open = new char[100_000];
        Arrays.fill(open, '[');

        assertThatThrownBy(() -> JsonReader.parse(new String(open)))
            .isInstanceOf(JsonReader.JsonException.class)
            .hasMessageContaining("too deeply nested");
    }

    @Test
    void acceptsTheMaximumDepth() throws Exception {
        String text = "[".repeat(JsonReader.MAX_DEPTH) + "]".repeat(JsonReader.MAX_DEPTH);

        assertThat(JsonReader.parse(text)).isInstanceOf(List.class);
    }
}
