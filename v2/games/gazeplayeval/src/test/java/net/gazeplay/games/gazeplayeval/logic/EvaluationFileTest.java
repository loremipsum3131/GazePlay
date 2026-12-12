package net.gazeplay.games.gazeplayeval.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvaluationFileTest {

    private static final String ITEM =
        "[\"car.jpg\", \"a car\", \"bike.jpg\", \"a bike\", \"bike.mp3\", \"bike\", \"Second\", \"PHO,SEM\"]";

    @Test
    void readsTheExampleEvaluation() throws Exception {
        Evaluation evaluation = EvaluationFile.parse(example());

        assertThat(evaluation.name()).isEqualTo("Demo");
        assertThat(evaluation.report()).isTrue();
        assertThat(evaluation.items()).hasSize(2);
        assertThat(evaluation.items().getFirst()).isEqualTo(new Evaluation.Item("red.png", "a red square",
            "blue.png", "a blue square", "red.mp3", "the word red", true, "COL"));
        assertThat(evaluation.items().get(1).firstWins()).isFalse();
        assertThat(evaluation.scores()).containsExactly(new Evaluation.Score("Colours", "COL", 1, 2),
            new Evaluation.Score("Shapes", "SHA", 2, 2));
    }

    @Test
    void readsScalarsAsGsonDid() throws Exception {
        Evaluation evaluation = EvaluationFile.parse("{\"EvalName\": 12, \"Output\": \"all\","
            + " \"Scores\": [[\"Total\", 7, \"3\", 10.9]],"
            + " \"Assets\": [[\"a.png\", 1, \"b.png\", true, \"s.wav\", \"\", \"first\", \"7\"]]}");

        assertThat(evaluation.name()).isEqualTo("12");
        assertThat(evaluation.scores()).containsExactly(new Evaluation.Score("Total", "7", 3, 10));
        Evaluation.Item item = evaluation.items().getFirst();
        assertThat(item.firstDescription()).isEqualTo("1");
        assertThat(item.secondDescription()).isEqualTo("true");
        // v1 compared with "First" exactly: anything else is the second picture.
        assertThat(item.firstWins()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"csv,true", "xls,true", "all,true", "pdf,false", "CSV,false"})
    void writesAReportForTheV1Outputs(String output, boolean report) throws Exception {
        Evaluation evaluation = EvaluationFile.parse("{\"EvalName\": \"E\", \"Output\": \"" + output
            + "\", \"Scores\": [], \"Assets\": [" + ITEM + "]}");

        assertThat(evaluation.report()).isEqualTo(report);
    }

    @Test
    void writesNoReportWithoutOutput() throws Exception {
        assertThat(EvaluationFile.parse("{\"EvalName\": \"E\", \"Scores\": [], \"Assets\": [" + ITEM + "]}").report())
            .isFalse();
    }

    @Test
    void neverReadsTheIdentity() throws Exception {
        // v1 read "Profil" when "Anonymous" was false; a missing or malformed profile does not matter any more.
        Evaluation evaluation = EvaluationFile.parse("{\"EvalName\": \"E\", \"Anonymous\": \"false\","
            + " \"Profil\": 42, \"Scores\": [], \"Assets\": [" + ITEM + "]}");

        assertThat(evaluation.toString()).doesNotContain("Profil").doesNotContain("42");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "<not json>|invalid JSON, line 1, column 1: unexpected character '<'",
        "[]|the file is not a JSON object",
        "{\"Scores\": [], \"Assets\": []}|\"EvalName\" is missing",
        "{\"EvalName\": \"E\", \"Assets\": []}|\"Scores\" is missing",
        "{\"EvalName\": \"E\", \"Scores\": []}|\"Assets\" is missing",
        "{\"EvalName\": \"E\", \"Scores\": [], \"Assets\": []}|\"Assets\" has no item",
        "{\"EvalName\": \"E\", \"Scores\": {}, \"Assets\": []}|\"Scores\" is not an array",
        "{\"EvalName\": [], \"Scores\": [], \"Assets\": []}|a text is expected in EvalName",
        "{\"EvalName\": \"E\", \"Scores\": [[\"a\", \"b\", 1]], \"Assets\": []}|Scores[0] has 3 values instead of 4",
        "{\"EvalName\": \"E\", \"Scores\": [[\"a\", \"b\", \"x\", 1]], \"Assets\": []}|a whole number is expected in Scores[0]",
        "{\"EvalName\": \"E\", \"Scores\": [[\"a\", \"b\", 1e99, 1]], \"Assets\": []}|a whole number is expected in Scores[0]",
        "{\"EvalName\": \"E\", \"Scores\": [], \"Assets\": [[\"a\", \"b\"]]}|Assets[0] has 2 values instead of 8",
        "{\"EvalName\": \"E\", \"Scores\": [], \"Assets\": [[\"a\", null, \"c\", \"d\", \"e\", \"f\", \"g\", \"h\"]]}"
            + "|a text is expected in Assets[0]",
    })
    void explainsWhatIsWrong(String json, String message) {
        assertThatThrownBy(() -> EvaluationFile.parse(json))
            .isInstanceOf(EvaluationFile.InvalidEvaluationException.class)
            .hasMessage(message);
    }

    /** The example evaluation of the test resources ({@code evals/demo}). */
    static String example() throws IOException {
        try (InputStream in = EvaluationFileTest.class.getResourceAsStream("/evals/demo/config.json")) {
            assertThat(in).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
