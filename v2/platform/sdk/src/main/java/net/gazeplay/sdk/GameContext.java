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

    /**
     * Actions of the caregiver, by click only (v1 buttons that worked by click: load an image, open a file). Never
     * needed by the player.
     */
    Caregiver caregiver();

    /** Small texts kept for the profile from one game to the next (high scores), ADR-0014. */
    GameStorage storage();

    /**
     * The number chosen with the variant on the variant screen ({@link NumberedVariant}), or its default value when
     * the game was started otherwise (command line).
     *
     * @throws IllegalStateException when the variant takes no number
     */
    int variantNumber();

    /**
     * The user's folder chosen with the variant on the variant screen ({@link UserFolderVariant}: v1 gazeplayEval,
     * one variant per folder of {@code evals/}); empty when the game was started otherwise (command line): the game
     * should then say that no folder was chosen.
     *
     * @throws IllegalStateException when the variant is not a {@link UserFolderVariant} with a folder
     */
    java.util.Optional<String> variantFolder();

    /**
     * Read-only access to {@code <files directory>/<folder>/} (v1 {@code FILE_DIR}): texts, pictures and sounds the
     * user put there (v1 gazeplayEval: {@code evals}).
     *
     * @param folder a simple name ({@link UserFolderVariant#FOLDER_PATTERN})
     * @throws IllegalArgumentException for any other folder name
     */
    UserFiles userFiles(String folder);

    /**
     * Read-only access to the folder chosen with the variant ({@link UserFolderVariant}), paths relative to it:
     * {@code <files directory>/<userFolder()>/<variantFolder()>/}, or the v1 folder of
     * {@link UserFolderVariant#legacyFolderSetting()} when the caregiver chose it, or when the game was started
     * without a chosen folder (command line) and that setting names one. When there is no folder at all, every read
     * gives nothing: the game should then say that no folder was chosen.
     *
     * @throws IllegalStateException when the variant is not a {@link UserFolderVariant} with a folder
     */
    UserFiles variantFiles();

    /** Report of the results, written next to the profile's statistics (ADR-0015). */
    Report report();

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
