package net.gazeplay.games.gazeplayeval.logic;

import org.junit.jupiter.api.Test;

import java.text.MessageFormat;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationReportTest {

    /** The French texts (the v1 report was in French). */
    private static final Map<String, String> FRENCH = Map.ofEntries(
        Map.entry("report.name", "Nom de l'évaluation"),
        Map.entry("report.date", "Fait le"),
        Map.entry("report.duration", "Temps de l'évaluation"),
        Map.entry("report.durationValue", "{0,number,0.#} secondes"),
        Map.entry("report.images", "Nombre d'images"),
        Map.entry("report.sounds", "Nombre de sons"),
        Map.entry("report.addedManually", "Nombre d'items ajoutés manuellement"),
        Map.entry("report.item", "Item {0}"),
        Map.entry("report.imageName", "Nom de l'image"),
        Map.entry("report.imageDescription", "Description de l'image"),
        Map.entry("report.sound", "Son utilisé"),
        Map.entry("report.soundDescription", "Description du son"),
        Map.entry("report.result", "Résultat"),
        Map.entry("report.correct", "Correct"),
        Map.entry("report.incorrect", "Incorrect"),
        Map.entry("report.scores", "Scores"));

    private static String text(String key, Object... arguments) {
        String pattern = FRENCH.get(key);
        return arguments.length == 0 ? pattern : new MessageFormat(pattern, Locale.FRENCH).format(arguments);
    }

    @Test
    void laysTheReportOutAsTheV1Workbook() throws Exception {
        EvaluationProgress progress = new EvaluationProgress(EvaluationFile.parse(EvaluationFileTest.example()));
        progress.addedManually();
        progress.wrong();

        List<List<String>> rows = EvaluationReport.rows(progress, "12 décembre 2026", Duration.ofMillis(61_250),
            EvaluationReportTest::text);

        assertThat(rows.subList(0, 6)).containsExactly(
            List.of("Nom de l'évaluation", "Demo"),
            List.of("Fait le", "12 décembre 2026"),
            List.of("Temps de l'évaluation", "61,2 secondes"),
            List.of("Nombre d'images", "2"),
            List.of("Nombre de sons", "2"),
            List.of("Nombre d'items ajoutés manuellement", "1"));
        assertThat(rows.subList(6, 15)).containsExactly(
            List.of(),
            List.of("Item 1"),
            List.of("Nom de l'image", "red.png"),
            List.of("Description de l'image", "a red square"),
            List.of("Nom de l'image", "blue.png"),
            List.of("Description de l'image", "a blue square"),
            List.of("Son utilisé", "red.mp3"),
            List.of("Description du son", "the word red"),
            List.of("Résultat", "Correct"));
        assertThat(rows.get(23)).containsExactly("Résultat", "Incorrect");
        assertThat(rows.subList(24, rows.size())).containsExactly(
            List.of(),
            List.of("Scores"),
            List.of("Colours", "1 / 2"),
            List.of("Shapes", "0 / 2"));
    }

    @Test
    void leavesTheResultOfAnItemNotReachedEmpty() {
        Evaluation evaluation = new Evaluation("E", true, List.of(
            new Evaluation.Item("a", "", "b", "", "s", "", true, ""),
            new Evaluation.Item("a", "", "b", "", "s", "", true, "")), List.of());

        List<List<String>> rows = EvaluationReport.rows(new EvaluationProgress(evaluation), "d", Duration.ZERO,
            EvaluationReportTest::text);

        assertThat(rows).filteredOn(row -> !row.isEmpty() && row.getFirst().equals("Résultat"))
            .containsExactly(List.of("Résultat", ""), List.of("Résultat", ""));
    }

    @Test
    void neverContainsTheIdentityOfTheConfigFile() throws Exception {
        String json = EvaluationFileTest.example().replace("\"Anonymous\": \"true\",",
            "\"Anonymous\": \"false\", \"Profil\": [\"Dupont\", \"Jeanne\", \"Féminin\", \"12\", \"03/04/2014\","
                + " \"Grenoble\"],");
        EvaluationProgress progress = new EvaluationProgress(EvaluationFile.parse(json));
        progress.correct();
        progress.correct();

        String report = EvaluationReport.rows(progress, "d", Duration.ZERO, EvaluationReportTest::text).toString();

        assertThat(json).contains("Dupont");
        assertThat(report).doesNotContain("Dupont", "Jeanne", "Féminin", "03/04/2014", "2014", "Grenoble");
    }
}
