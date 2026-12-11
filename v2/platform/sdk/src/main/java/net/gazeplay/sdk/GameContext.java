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

    /** Keys of the keyboard (never the application's quit key). */
    Keyboard keyboard();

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

    /**
     * The v1 win transition ({@code playWinTransition}): after {@code delay}, confetti fall and a "Bravo" picture
     * zooms in and out to applause (if {@link Settings#rewardSoundEnabled()}) for about 7 s; {@code then} runs
     * at the end, unless the game has ended meanwhile. A call while a transition is playing is ignored, as in
     * v1. The game's targets stay active, as in v1.
     */
    void celebrate(java.time.Duration delay, Runnable then);

    /** {@link #celebrate(java.time.Duration, Runnable)} without delay. */
    default void celebrate(Runnable then) {
        celebrate(java.time.Duration.ZERO, then);
    }

    /**
     * Ends the round (v1 {@code showRoundStats}): the game ends and the application offers to play again (a
     * new game, as the v1 "continue" button) or to return to the menu.
     */
    void endRound();

    /** Ends the game and returns to the menu (also triggered by the quit key). */
    void endGame();
}
