package net.gazeplay.core.stats;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;

/**
 * One recorded game: what a v2 {@code -session.json} file holds (ADR-0011), or what could be read from a v1
 * {@code -replayData.json} file.
 *
 * @param formatVersion        2 for a v2 file, 1 for a v1 file
 * @param gameId               v2 game identifier, empty for a v1 file
 * @param legacyName           v1 name of the game (v1 {@code gameName}), empty for a game created in v2
 * @param variant              variant name, empty if none
 * @param seed                 seed of the game's random generator
 * @param start                start of the game
 * @param end                  end of the game (not before {@code start})
 * @param areaWidth            width of the game area in pixels (v1: the aspect ratio), 0 if unknown
 * @param areaHeight           height of the game area in pixels (v1: 1), 0 if unknown
 * @param goalsReached         goals reached
 * @param goalsToReach         goals to reach
 * @param mistakes             mistakes
 * @param durationsBetweenGoals milliseconds from the start to the first goal, then between goals
 * @param trace                gaze and pointer positions (empty in a summary)
 */
public record SessionRecord(int formatVersion, String gameId, String legacyName, String variant, long seed,
                            OffsetDateTime start, OffsetDateTime end, double areaWidth, double areaHeight,
                            int goalsReached, int goalsToReach, int mistakes, List<Long> durationsBetweenGoals,
                            GazeTrace trace) {

    public SessionRecord {
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(legacyName, "legacyName");
        Objects.requireNonNull(variant, "variant");
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        Objects.requireNonNull(trace, "trace");
        if (gameId.isEmpty() && legacyName.isEmpty()) {
            throw new IllegalArgumentException("A session needs a game id or a legacy name");
        }
        if (end.isBefore(start)) {
            end = start;
        }
        durationsBetweenGoals = List.copyOf(durationsBetweenGoals);
    }

    /** Length of the game. */
    public Duration duration() {
        return Duration.between(start, end);
    }

    /** Name of the game for display and folders: the v1 name if any, else the v2 identifier. */
    public String gameName() {
        return legacyName.isEmpty() ? gameId : legacyName;
    }
}
