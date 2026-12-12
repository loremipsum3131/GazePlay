package net.gazeplay.sdk;

import java.util.List;
import java.util.function.Consumer;

/**
 * Report of the results of a game, as a table written as a CSV file next to the profile's statistics (v1
 * gazeplayEval wrote a text file and an Excel workbook; ADR-0015, proposed):
 * {@code <profile>/statistics/<game>/<date>/<date-time>-report.csv}, UTF-8, so that the statistics screen exports it
 * and deletes it with the rest of the profile's statistics, and their retention ({@code STATS_RETENTION_DAYS})
 * applies to it. When the profile records no statistics ({@code STATS_RECORDING = none}), nothing is written.
 * <p>
 * <b>Personal data</b>: a report is about one person and may reveal health information. Put in it only what the
 * caregiver needs to read the results (items, answers, scores, date, duration); never an identity (name, birth date,
 * birth place): the report is already kept in the person's profile. Nothing is ever sent out of the computer.
 */
public interface Report {

    /** Most rows of a report. */
    int MAX_ROWS = 10_000;

    /** Most cells in a row. */
    int MAX_COLUMNS = 64;

    /** Longest cell, in characters. */
    int MAX_CELL_CHARS = 4096;

    /** What happened to a report. */
    enum Outcome {
        /** Written in the profile's statistics (or, in tests without a profile, kept in memory). */
        SAVED,
        /** Not written: the profile records no statistics ({@code STATS_RECORDING = none}). */
        NOT_RECORDED,
        /** Not written: the writing failed (logged). */
        FAILED
    }

    /**
     * Writes {@code rows} (each a list of cells; rows may have different lengths) as a new report, in the background.
     * Cells are written as text: one that a spreadsheet would run as a formula (starting with {@code = + - @}, a
     * tab or a carriage return, unless it is a number) is prefixed with {@code '}. {@code onDone} receives the
     * outcome on the JavaFX thread unless the game has ended meanwhile (the report is written anyway).
     *
     * @throws IllegalArgumentException when the table is empty, or exceeds {@link #MAX_ROWS}, {@link #MAX_COLUMNS} or
     *                                  {@link #MAX_CELL_CHARS}, or a cell is null
     */
    void save(List<List<String>> rows, Consumer<Outcome> onDone);
}
