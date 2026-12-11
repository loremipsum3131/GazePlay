package net.gazeplay.sdk;

import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.scene.layout.Pane;

import java.util.random.RandomGenerator;

/**
 * Everything a game may use. Provided by the application; valid until the game ends.
 * All methods must be called on the JavaFX application thread.
 */
public interface GameContext {

    /** The game area. Emptied and detached when the game ends. */
    Pane root();

    /** Width of the game area. */
    ReadOnlyDoubleProperty widthProperty();

    /** Height of the game area. */
    ReadOnlyDoubleProperty heightProperty();

    /** Gaze (eye tracker and mouse) interactions. */
    GazeInteractions gaze();

    /** Images and media of the game, relative to its {@code games/<id>/} resource folder. */
    Assets assets();

    /** Sound effects. */
    Audio audio();

    /**
     * The user's images of {@code <files directory>/images/<folder>} (e.g. {@code "portraits"}), or the default
     * images when that folder is missing or empty. Read-only: unlike v1, the folder is never created.
     *
     * @param folder a simple name: letters, digits, {@code _} and {@code -}
     * @throws IllegalArgumentException for any other folder name
     */
    UserImages userImages(String folder);

    /** Texts of the game in the user's language. */
    Translations translations();

    /** The user's settings (read-only). */
    Settings settings();

    /** Statistics of the current session. */
    GameStats stats();

    /** Lifetime of everything the game creates. */
    GameScope scope();

    /** Random numbers for the game; seeded so that a session can be replayed. */
    RandomGenerator random();

    /** Ends the game and returns to the menu (also triggered by the quit key). */
    void endGame();
}
