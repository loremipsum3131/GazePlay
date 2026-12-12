package net.gazeplay.core.settings;

import net.gazeplay.core.sing.SingSettings;
import net.gazeplay.core.stats.StatsPolicy;
import net.gazeplay.sdk.Settings;

import java.util.Objects;

/**
 * Settings of the application: what games see ({@link Settings}) plus what only the application uses.
 *
 * @param game       settings visible to games
 * @param eyeTracker {@code EYE_TRACKER}: {@code mouse_control}, {@code tobii} or {@code eyetribe}
 * @param quitKey    {@code QUIT_KEY}: name of the JavaFX {@code KeyCode} that leaves a game, default {@code Q}
 * @param filesDirectory {@code FILE_DIR}: the user's files (images...), default {@code ~/GazePlay/files}
 * @param gazeCursor {@code GAZE_DRIVEN_CURSOR} (v2 only, ignored by v1), default {@link GazeCursor#OFF}: whether
 *                   the mouse pointer is moved by the user's gaze through another program (Tobii Dynavox TD
 *                   Control), which may also click where the user looks
 * @param statistics {@code STATS_RECORDING} and {@code STATS_RETENTION_DAYS} (v2 only, ADR-0012), default
 *                   {@link StatsPolicy#DEFAULT}: the full trace, kept forever, as v1
 * @param hiddenGames {@code HIDDEN_GAMES} (v2 only), default {@link HiddenGames#NONE}: games left out of the home
 *                    screen
 * @param sing       {@code SING_ENABLED} and {@code SING_VIDEOS} (v2 only, ADR-0017), default
 *                   {@link SingSettings#DEFAULT}: "Let's sing" off
 */
public record AppSettings(Settings game, String eyeTracker, String quitKey, java.nio.file.Path filesDirectory,
                          GazeCursor gazeCursor, StatsPolicy statistics, HiddenGames hiddenGames, SingSettings sing) {

    /**
     * Pointer moved by the gaze through another program that may click after a fixation ({@code GAZE_DRIVEN_CURSOR}).
     * Menu tiles then ignore clicks (GazePlay's own fixation selects, armed only after the gaze left the tile):
     * a click of that program after GazePlay's selection would otherwise select on the next screen.
     */
    public enum GazeCursor {
        /** {@code false} (default): a real mouse, or a pointer that never clicks by itself. */
        OFF,
        /** {@code true}: the in-game home button asks for a confirmation elsewhere on the screen. */
        CONFIRM,
        /** {@code keyboard}: no in-game home button, the quit key only (users who cannot read a confirmation). */
        KEYBOARD;

        /** The value of {@code GAZE_DRIVEN_CURSOR} (false when missing or unknown). */
        public static GazeCursor parse(String value) {
            if (value == null) {
                return OFF;
            }
            return switch (value.trim().toLowerCase(java.util.Locale.ROOT)) {
                case "true", "confirm" -> CONFIRM;
                case "keyboard" -> KEYBOARD;
                default -> OFF;
            };
        }
    }

    /** Settings without a gaze-driven cursor. */
    public AppSettings(Settings game, String eyeTracker, String quitKey, java.nio.file.Path filesDirectory) {
        this(game, eyeTracker, quitKey, filesDirectory, GazeCursor.OFF);
    }

    /** Settings with the default statistics policy (v1 behaviour). */
    public AppSettings(Settings game, String eyeTracker, String quitKey, java.nio.file.Path filesDirectory,
                       GazeCursor gazeCursor) {
        this(game, eyeTracker, quitKey, filesDirectory, gazeCursor, StatsPolicy.DEFAULT);
    }

    /** Settings that hide no game. */
    public AppSettings(Settings game, String eyeTracker, String quitKey, java.nio.file.Path filesDirectory,
                       GazeCursor gazeCursor, StatsPolicy statistics) {
        this(game, eyeTracker, quitKey, filesDirectory, gazeCursor, statistics, HiddenGames.NONE);
    }

    /** Settings without "Let's sing" (off, default videos). */
    public AppSettings(Settings game, String eyeTracker, String quitKey, java.nio.file.Path filesDirectory,
                       GazeCursor gazeCursor, StatsPolicy statistics, HiddenGames hiddenGames) {
        this(game, eyeTracker, quitKey, filesDirectory, gazeCursor, statistics, hiddenGames, SingSettings.DEFAULT);
    }

    /** Whether the pointer is moved by the gaze through another program. */
    public boolean gazeDrivenCursor() {
        return gazeCursor != GazeCursor.OFF;
    }

    /** The same settings with {@link #gazeCursor()} set (command-line override). */
    public AppSettings withGazeCursor(GazeCursor value) {
        return new AppSettings(game, eyeTracker, quitKey, filesDirectory, value, statistics, hiddenGames, sing);
    }

    public AppSettings {
        Objects.requireNonNull(game, "game");
        Objects.requireNonNull(eyeTracker, "eyeTracker");
        Objects.requireNonNull(quitKey, "quitKey");
        Objects.requireNonNull(filesDirectory, "filesDirectory");
        Objects.requireNonNull(gazeCursor, "gazeCursor");
        Objects.requireNonNull(statistics, "statistics");
        Objects.requireNonNull(hiddenGames, "hiddenGames");
        Objects.requireNonNull(sing, "sing");
    }
}
