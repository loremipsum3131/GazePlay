package net.gazeplay.games.gazeplayeval.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads the {@code config.json} of an evaluation, as v1 {@code GazeplayEval.loadGame} with Gson:
 * <pre>{@code
 * {
 *   "EvalName": "Words",
 *   "Output": "csv",
 *   "Scores": [ ["Phonology", "PHO", 1, 10], ... ],
 *   "Assets": [ ["car.jpg", "a car", "bike.jpg", "a bike", "bike.mp3", "bike", "Second", "PHO,SEM"], ... ]
 * }
 * }</pre>
 * Scalars are read as Gson's {@code getAsString}/{@code getAsInt} read them (a number where a text is expected is
 * its text, a text where a number is expected is parsed). The person's identity v1 read when {@code Anonymous} was
 * not {@code true} ({@code Profil}: name, first name, gender, age, birth date and place) is <b>never read</b>
 * (ADR-0015). A file v1 could not read (it crashed) gives an {@link InvalidEvaluationException} with a clear message,
 * and so does an evaluation without items.
 */
public final class EvaluationFile {

    /** {@code Output} values that write a report (v1: {@code csv}, {@code xls}, {@code all}; all are CSV now). */
    public static final Set<String> REPORT_OUTPUTS = Set.of("csv", "xls", "all");

    /** Columns of an {@code Assets} row. */
    static final int ITEM_COLUMNS = 8;
    /** Columns of a {@code Scores} row. */
    static final int SCORE_COLUMNS = 4;

    private EvaluationFile() {
    }

    /** The content of a {@code config.json} that cannot be used; the message says why, in English. */
    public static final class InvalidEvaluationException extends Exception {

        private static final long serialVersionUID = 1L;

        InvalidEvaluationException(String message) {
            super(message);
        }
    }

    /**
     * The evaluation described by {@code json}.
     *
     * @throws InvalidEvaluationException when it is not valid JSON or misses what v1 needed
     */
    public static Evaluation parse(String json) throws InvalidEvaluationException {
        Object root;
        try {
            root = JsonReader.parse(json);
        } catch (JsonReader.JsonException e) {
            throw new InvalidEvaluationException(e.getMessage());
        }
        if (!(root instanceof Map<?, ?> object)) {
            throw new InvalidEvaluationException("the file is not a JSON object");
        }
        String name = text(member(object, "EvalName"), "EvalName");
        Object output = object.get("Output");
        boolean report = output != null && REPORT_OUTPUTS.contains(text(output, "Output"));
        List<Evaluation.Score> scores = new ArrayList<>();
        List<?> scoreRows = array(member(object, "Scores"), "Scores");
        for (int i = 0; i < scoreRows.size(); i++) {
            String where = "Scores[" + i + "]";
            List<?> row = row(scoreRows.get(i), where, SCORE_COLUMNS);
            scores.add(new Evaluation.Score(text(row.get(0), where), text(row.get(1), where), integer(row.get(2), where),
                integer(row.get(3), where)));
        }
        List<Evaluation.Item> items = new ArrayList<>();
        List<?> itemRows = array(member(object, "Assets"), "Assets");
        for (int i = 0; i < itemRows.size(); i++) {
            String where = "Assets[" + i + "]";
            List<?> row = row(itemRows.get(i), where, ITEM_COLUMNS);
            String[] cells = new String[ITEM_COLUMNS];
            for (int column = 0; column < ITEM_COLUMNS; column++) {
                cells[column] = text(row.get(column), where);
            }
            // v1: Objects.equals(value, "First"), anything else means the second picture.
            items.add(new Evaluation.Item(cells[0], cells[1], cells[2], cells[3], cells[4], cells[5],
                "First".equals(cells[6]), cells[7]));
        }
        if (items.isEmpty()) {
            throw new InvalidEvaluationException("\"Assets\" has no item");
        }
        return new Evaluation(name, report, items, scores);
    }

    private static Object member(Map<?, ?> object, String name) throws InvalidEvaluationException {
        Object value = object.get(name);
        if (value == null) {
            throw new InvalidEvaluationException("\"" + name + "\" is missing");
        }
        return value;
    }

    private static List<?> array(Object value, String where) throws InvalidEvaluationException {
        if (value instanceof List<?> list) {
            return list;
        }
        throw new InvalidEvaluationException("\"" + where + "\" is not an array");
    }

    private static List<?> row(Object value, String where, int columns) throws InvalidEvaluationException {
        List<?> row = array(value, where);
        if (row.size() < columns) {
            throw new InvalidEvaluationException(where + " has " + row.size() + " values instead of " + columns);
        }
        return row;
    }

    private static String text(Object value, String where) throws InvalidEvaluationException {
        if (value instanceof String || value instanceof JsonReader.JsonNumber || value instanceof Boolean) {
            return value.toString();
        }
        throw new InvalidEvaluationException("a text is expected in " + where);
    }

    /** v1 {@code getAsInt}: a number (its whole part) or a text holding a whole number. */
    private static int integer(Object value, String where) throws InvalidEvaluationException {
        InvalidEvaluationException invalid = new InvalidEvaluationException("a whole number is expected in " + where);
        if (value instanceof String string) {
            try {
                return Integer.parseInt(string);
            } catch (NumberFormatException e) {
                invalid.initCause(e);
                throw invalid;
            }
        }
        if (value instanceof JsonReader.JsonNumber number) {
            double parsed = Double.parseDouble(number.text());
            if (parsed >= Integer.MIN_VALUE && parsed <= Integer.MAX_VALUE) {
                return (int) parsed;
            }
        }
        throw invalid;
    }
}
