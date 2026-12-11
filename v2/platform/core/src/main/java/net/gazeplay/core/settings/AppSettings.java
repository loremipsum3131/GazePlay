package net.gazeplay.core.settings;

import net.gazeplay.sdk.Settings;

import java.util.Objects;

/**
 * Settings of the application: what games see ({@link Settings}) plus what only the application uses.
 *
 * @param game       settings visible to games
 * @param eyeTracker {@code EYE_TRACKER}: {@code mouse_control}, {@code tobii} or {@code eyetribe}
 * @param quitKey    {@code QUIT_KEY}: name of the JavaFX {@code KeyCode} that leaves a game, default {@code Q}
 * @param filesDirectory {@code FILE_DIR}: the user's files (images...), default {@code ~/GazePlay/files}
 * @param gazeDrivenCursor {@code GAZE_DRIVEN_CURSOR} (v2 only, ignored by v1), default false: the mouse pointer is
 *                         moved by the user's gaze through another program (Tobii Dynavox TD Control, Windows
 *                         Eye Control...), which may also click where the user looks. The in-game home button
 *                         then asks for a confirmation elsewhere on the screen, so that a gaze resting in its
 *                         corner never leaves the game.
 */
public record AppSettings(Settings game, String eyeTracker, String quitKey, java.nio.file.Path filesDirectory,
                          boolean gazeDrivenCursor) {

    /** Settings without a gaze-driven cursor. */
    public AppSettings(Settings game, String eyeTracker, String quitKey, java.nio.file.Path filesDirectory) {
        this(game, eyeTracker, quitKey, filesDirectory, false);
    }

    /** The same settings with {@link #gazeDrivenCursor()} set (command-line override). */
    public AppSettings withGazeDrivenCursor(boolean value) {
        return new AppSettings(game, eyeTracker, quitKey, filesDirectory, value);
    }

    public AppSettings {
        Objects.requireNonNull(game, "game");
        Objects.requireNonNull(eyeTracker, "eyeTracker");
        Objects.requireNonNull(quitKey, "quitKey");
        Objects.requireNonNull(filesDirectory, "filesDirectory");
    }
}
