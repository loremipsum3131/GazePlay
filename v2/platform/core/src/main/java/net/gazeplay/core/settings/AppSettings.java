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
 */
public record AppSettings(Settings game, String eyeTracker, String quitKey, java.nio.file.Path filesDirectory) {

    public AppSettings {
        Objects.requireNonNull(game, "game");
        Objects.requireNonNull(eyeTracker, "eyeTracker");
        Objects.requireNonNull(quitKey, "quitKey");
        Objects.requireNonNull(filesDirectory, "filesDirectory");
    }
}
