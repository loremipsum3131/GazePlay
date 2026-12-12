package net.gazeplay.games.gazeplayeval.logic;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The table of the results report (ADR-0015), laid out as the v1 Excel workbook ({@code createExcelFile}): a label
 * and a value per row. It holds the evaluation, the date, the duration, the counts, each item (pictures, sound and
 * result) and the scores, and <b>never</b> the person's identity: the report is kept in the person's profile.
 */
public final class EvaluationReport {

    /** Texts of the report, in the user's language. */
    public interface Labels {

        /** The text of {@code key} ({@code report.*} of the game's bundle), with {@code arguments}. */
        String text(String key, Object... arguments);
    }

    private EvaluationReport() {
    }

    /**
     * The rows of the report.
     *
     * @param date     when the evaluation ended, already formatted in the user's language
     * @param duration from the first item to the end
     */
    public static List<List<String>> rows(EvaluationProgress progress, String date, Duration duration, Labels labels) {
        Evaluation evaluation = progress.evaluation();
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(labels.text("report.name"), evaluation.name()));
        rows.add(List.of(labels.text("report.date"), date));
        rows.add(List.of(labels.text("report.duration"),
            labels.text("report.durationValue", duration.toMillis() / 1000.0)));
        // v1: as many pictures and sounds as items.
        String count = String.valueOf(evaluation.items().size());
        rows.add(List.of(labels.text("report.images"), count));
        rows.add(List.of(labels.text("report.sounds"), count));
        rows.add(List.of(labels.text("report.addedManually"), String.valueOf(progress.itemsAddedManually())));
        List<Optional<Boolean>> results = progress.results();
        for (int i = 0; i < evaluation.items().size(); i++) {
            Evaluation.Item item = evaluation.items().get(i);
            rows.add(List.of());
            rows.add(List.of(labels.text("report.item", i + 1)));
            rows.add(List.of(labels.text("report.imageName"), item.firstPicture()));
            rows.add(List.of(labels.text("report.imageDescription"), item.firstDescription()));
            rows.add(List.of(labels.text("report.imageName"), item.secondPicture()));
            rows.add(List.of(labels.text("report.imageDescription"), item.secondDescription()));
            rows.add(List.of(labels.text("report.sound"), item.sound()));
            rows.add(List.of(labels.text("report.soundDescription"), item.soundDescription()));
            String result = results.get(i)
                .map(correct -> labels.text(correct ? "report.correct" : "report.incorrect"))
                .orElse("");
            rows.add(List.of(labels.text("report.result"), result));
        }
        rows.add(List.of());
        rows.add(List.of(labels.text("report.scores")));
        int[] points = progress.points();
        for (int i = 0; i < evaluation.scores().size(); i++) {
            Evaluation.Score score = evaluation.scores().get(i);
            rows.add(List.of(score.name(), points[i] + " / " + score.max()));
        }
        return rows;
    }
}
