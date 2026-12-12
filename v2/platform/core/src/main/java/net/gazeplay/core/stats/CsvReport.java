package net.gazeplay.core.stats;

import net.gazeplay.sdk.Report;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The CSV text of a {@link Report} (ADR-0015): semicolon separator (what spreadsheets expect in French, where the
 * comma is the decimal separator), double quotes and CRLF as in RFC 4180, preceded by a UTF-8 byte-order mark so that
 * spreadsheets open accents correctly. A cell a spreadsheet would run as a formula is prefixed with
 * {@code '} (CSV injection), unless it is a plain number.
 */
public final class CsvReport {

    /** Byte-order mark: spreadsheets (Excel) read the file as UTF-8. */
    static final String BOM = "\uFEFF";
    private static final Pattern NUMBER = Pattern.compile("[+-]?\\d+([.,]\\d+)?");

    private CsvReport() {
    }

    /**
     * Checks the limits of {@link Report}.
     *
     * @throws IllegalArgumentException when the table is empty, too large or has a null cell
     */
    public static void check(List<List<String>> rows) {
        Objects.requireNonNull(rows, "rows");
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Empty report");
        }
        if (rows.size() > Report.MAX_ROWS) {
            throw new IllegalArgumentException("More than " + Report.MAX_ROWS + " rows");
        }
        for (List<String> row : rows) {
            Objects.requireNonNull(row, "row");
            if (row.size() > Report.MAX_COLUMNS) {
                throw new IllegalArgumentException("More than " + Report.MAX_COLUMNS + " cells in a row");
            }
            for (String cell : row) {
                if (cell == null) {
                    throw new IllegalArgumentException("Null cell");
                }
                if (cell.length() > Report.MAX_CELL_CHARS) {
                    throw new IllegalArgumentException("Cell longer than " + Report.MAX_CELL_CHARS + " characters");
                }
            }
        }
    }

    /** The CSV text of {@code rows} (checked with {@link #check}). */
    public static String format(List<List<String>> rows) {
        check(rows);
        StringBuilder out = new StringBuilder(BOM);
        for (List<String> row : rows) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) {
                    out.append(';');
                }
                out.append(cell(row.get(i)));
            }
            out.append("\r\n");
        }
        return out.toString();
    }

    /** One cell: neutralised if a spreadsheet would run it, quoted if needed. */
    static String cell(String value) {
        String text = value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0 && !NUMBER.matcher(text).matches()) {
            text = "'" + text;
        }
        if (text.indexOf(',') >= 0 || text.indexOf('"') >= 0 || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0
            || text.indexOf(';') >= 0) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }
}
