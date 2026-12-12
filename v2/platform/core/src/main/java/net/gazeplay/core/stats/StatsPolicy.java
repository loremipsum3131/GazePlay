package net.gazeplay.core.stats;

import java.util.Locale;
import java.util.Objects;

/**
 * What a profile keeps of its games (ADR-0012): how much of each game is recorded, and how long the v2
 * {@code -session.json} files are kept. The defaults are those of GazePlay 1.x: everything, forever.
 *
 * @param recording     {@code STATS_RECORDING}
 * @param retentionDays {@code STATS_RETENTION_DAYS}: v2 sessions older than this are deleted at start-up; 0 keeps
 *                      them forever
 */
public record StatsPolicy(Recording recording, int retentionDays) {

    /** GazePlay 1.x behaviour: the full trace, kept forever. */
    public static final StatsPolicy DEFAULT = new StatsPolicy(Recording.FULL, 0);

    /** Longest retention accepted (ten years): a larger value is a typing error, read as "forever". */
    public static final int MAX_RETENTION_DAYS = 3650;

    public StatsPolicy {
        Objects.requireNonNull(recording, "recording");
        if (retentionDays < 0 || retentionDays > MAX_RETENTION_DAYS) {
            throw new IllegalArgumentException("retentionDays out of range: " + retentionDays);
        }
    }

    /** Whether old sessions are deleted at start-up. */
    public boolean purges() {
        return retentionDays > 0;
    }

    /** How much of each game is recorded ({@code STATS_RECORDING}). */
    public enum Recording {
        /** {@code full} (default, as v1): results and the gaze and pointer positions. */
        FULL("full"),
        /** {@code summary}: goals, mistakes and durations, no position (no {@code points} in the file). */
        SUMMARY("summary"),
        /** {@code none}: no file is written. */
        NONE("none");

        private final String value;

        Recording(String value) {
            this.value = value;
        }

        /** The value written in {@code GazePlay.properties}. */
        public String value() {
            return value;
        }

        /** Whether the gaze and pointer positions are recorded. */
        public boolean positions() {
            return this == FULL;
        }

        /** The value of {@code STATS_RECORDING}; missing or unknown gives {@link #FULL} (v1 behaviour). */
        public static Recording parse(String text) {
            if (text != null) {
                String value = text.trim().toLowerCase(Locale.ROOT);
                for (Recording recording : values()) {
                    if (recording.value.equals(value)) {
                        return recording;
                    }
                }
            }
            return FULL;
        }
    }

    /**
     * The value of {@code STATS_RETENTION_DAYS}: a number of days, 0 for forever. Missing, invalid, negative or
     * beyond {@link #MAX_RETENTION_DAYS} gives 0: nothing is ever deleted because of a malformed value.
     */
    public static int parseRetentionDays(String text) {
        try {
            int days = Integer.parseInt(text == null ? "" : text.trim());
            return days >= 0 && days <= MAX_RETENTION_DAYS ? days : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
