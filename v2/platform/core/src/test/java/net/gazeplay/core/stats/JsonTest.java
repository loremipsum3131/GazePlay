package net.gazeplay.core.stats;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonTest {

    @Test
    void readsEveryKindOfValue() throws IOException {
        Object value = JsonReader.parse(
            " {\"a\": [1, -2, 3.5, 1e3, true, false, null], \"b\": {\"c\": \"x\\u00e9\\n\\\"\"}, \"d\": []} ");
        assertThat(value).isEqualTo(Map.of(
            "a", java.util.Arrays.asList(1L, -2L, 3.5, 1000.0, true, false, null),
            "b", Map.of("c", "xé\n\""),
            "d", List.of()));
    }

    @Test
    void largeIntegersBecomeDoubles() throws IOException {
        assertThat(JsonReader.parse("123456789012345678")).isEqualTo(123456789012345678L);
        assertThat(JsonReader.parse("12345678901234567890")).isEqualTo(1.2345678901234567e19);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "{", "{\"a\":1", "{\"a\" 1}", "{a:1}", "[1,]", "[1 2]", "01", "1.", "-", "1e", "tru", "nul",
        "\"abc", "\"\\x\"", "\"\\u12g4\"", "\"a\u0001\"", "{} {}", "{\"a\":1}x", "[1]]", "1e999", "NaN",
    })
    void malformedDocumentsAreRejected(String json) {
        assertThatThrownBy(() -> JsonReader.parse(json)).isInstanceOf(MalformedJsonException.class);
    }

    @Test
    void deepNestingIsRejected() {
        String bomb = "[".repeat(10_000) + "]".repeat(10_000);
        assertThatThrownBy(() -> JsonReader.parse(bomb)).isInstanceOf(MalformedJsonException.class)
            .hasMessageContaining("nested");
    }

    @Test
    void documentsLongerThanTheLimitAreRejected() {
        String json = "[" + "1,".repeat(1000) + "1]";
        assertThatThrownBy(() -> JsonReader.parse(new StringReader(json), 100))
            .isInstanceOf(MalformedJsonException.class).hasMessageContaining("longer");
    }

    @Test
    void skippedAndStreamedMembersAreLeftOut() throws IOException {
        List<Object> streamed = new ArrayList<>();
        Object value = JsonReader.parse(new StringReader(
                "{\"keep\":1,\"skip\":[1,{\"x\":2}],\"stream\":[[1,2],[3,4]],\"inner\":{\"skip\":5}}"),
            1000, Set.of("skip"), Map.of("stream", streamed::add));
        assertThat(value).isEqualTo(Map.of("keep", 1L, "inner", Map.of("skip", 5L)));
        assertThat(streamed).containsExactly(List.of(1L, 2L), List.of(3L, 4L));
    }

    @Test
    void tooManyValuesAreRejected() {
        String json = "[" + "0,".repeat(JsonReader.MAX_VALUES) + "0]";
        assertThatThrownBy(() -> JsonReader.parse(new StringReader(json), json.length()))
            .isInstanceOf(MalformedJsonException.class).hasMessageContaining("values");
    }

    @Test
    void streamedElementsDoNotCountOnceConsumed() throws IOException {
        String json = "{\"stream\":[" + "[1,2],".repeat(JsonReader.MAX_VALUES) + "[1,2]]}";
        long[] count = {0};
        JsonReader.parse(new StringReader(json), json.length(), Set.of(), Map.of("stream", element -> count[0]++));
        assertThat(count[0]).isEqualTo(JsonReader.MAX_VALUES + 1L);
    }

    @Test
    void onlyTheKeptMembersAreBuilt() throws IOException {
        Object value = JsonReader.parseKeeping(new StringReader(
            "{\"keep\":{\"a\":1},\"other\":[1,2,3],\"inner\":{\"x\":1}}"), 1000, Set.of("keep"));
        assertThat(value).isEqualTo(Map.of("keep", Map.of("a", 1L)));
        assertThatThrownBy(() -> JsonReader.parseKeeping(new StringReader("{\"other\":[1,}"), 100, Set.of("keep")))
            .as("left out, but still checked").isInstanceOf(MalformedJsonException.class);
    }

    @Test
    void skippedMembersAreStillChecked() {
        assertThatThrownBy(() -> JsonReader.parse(new StringReader("{\"skip\":[1,}"), 100, Set.of("skip")))
            .isInstanceOf(MalformedJsonException.class);
    }

    @Test
    void writtenDocumentsAreReadBack() throws IOException {
        StringWriter out = new StringWriter();
        new JsonWriter(out).beginObject()
            .name("text").value("quote \" backslash \\ newline \n tab \t control \u0001 line \u2028 é")
            .name("numbers").beginArray().value(1).value(-2.5).value(true).value((String) null).endArray()
            .name("empty").beginObject().endObject()
            .endObject();
        assertThat(JsonReader.parse(out.toString())).isEqualTo(Map.of(
            "text", "quote \" backslash \\ newline \n tab \t control \u0001 line \u2028 é",
            "numbers", java.util.Arrays.asList(1L, -2.5, true, null),
            "empty", Map.of()));
    }

    @Test
    void fractionsHaveFourDecimals() throws IOException {
        StringWriter out = new StringWriter();
        new JsonWriter(out).beginArray().fraction(0.5).fraction(0.123456).fraction(1).fraction(0)
            .fraction(0.00004).fraction(0.00006).fraction(-0.25).endArray();
        assertThat(out).hasToString("[0.5,0.1235,1,0,0,0.0001,-0.25]");
    }

    @Test
    void misuseFailsFast() {
        StringWriter out = new StringWriter();
        assertThatThrownBy(() -> new JsonWriter(out).beginObject().value(1)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JsonWriter(out).beginArray().name("a")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JsonWriter(out).beginArray().endObject()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JsonWriter(out).value(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }
}
