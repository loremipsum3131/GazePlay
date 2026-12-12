package net.gazeplay.sdk;

import javafx.scene.image.Image;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Read-only access to one folder of the user's files directory, {@code <files directory>/<folder>/} (v1
 * {@code FILE_DIR}; v1 gazeplayEval: {@code evals/<evaluation>/config.json}, its images and sounds). Paths are
 * relative to that folder, made of names separated by {@code /}; nothing outside it can be reached: no absolute
 * path, no {@code ..}, no hidden name, no link below the files directory. Nothing is ever written, created or
 * copied.
 * <p>
 * Every read runs in the background (never on the JavaFX thread), in call order; the result comes back on the
 * JavaFX thread unless the game has ended. A file that cannot be used (missing, too large, wrong format, link,
 * corrupted) gives an empty result, logged with its name only; so does an unexpected failure of the read: the game is
 * always answered. Released when the game ends.
 */
public interface UserFiles {

    /**
     * Allowed names of files and folders: letters (accents included), digits, spaces and {@code _ - . , ( ) ' + &},
     * 1 to 128 characters, not starting with a dot.
     */
    Pattern NAME_PATTERN = Pattern.compile("[\\p{L}\\p{N}_ (),'+&-][\\p{L}\\p{N}_ .(),'+&-]{0,127}");

    /** Most names in a path. */
    int MAX_DEPTH = 4;

    /** Largest text file read (1 MiB). */
    long MAX_TEXT_BYTES = 1024L * 1024;

    /** Largest picture file read (16 MiB). */
    long MAX_MEDIA_BYTES = 16L * 1024 * 1024;

    /** Largest sound file read (4 MiB: a spoken question, a short sound; loaded whole in memory). */
    long MAX_SOUND_BYTES = 4L * 1024 * 1024;

    /** Most entries returned by {@link #list}. */
    int MAX_ENTRIES = 1000;

    /** Picture extensions read by {@link #image} (formats JavaFX decodes). */
    List<String> IMAGE_EXTENSIONS = List.of("png", "jpg", "jpeg", "gif", "bmp");

    /** Sound extensions read by {@link #sound} (formats JavaFX plays). */
    List<String> SOUND_EXTENSIONS = List.of("wav", "mp3", "m4a");

    /**
     * The names in the folder {@code path} ({@code ""}: the folder itself), files and folders, sorted, only those
     * matching {@link #NAME_PATTERN} and not links, at most {@link #MAX_ENTRIES}; empty when the folder is missing.
     *
     * @throws IllegalArgumentException for an invalid path
     */
    void list(String path, Consumer<List<String>> then);

    /**
     * The text of the file {@code path}, UTF-8 (a byte-order mark is skipped), at most {@link #MAX_TEXT_BYTES};
     * empty when it cannot be read or is not valid UTF-8.
     *
     * @throws IllegalArgumentException for an invalid path
     */
    void readText(String path, Consumer<Optional<String>> then);

    /**
     * As {@link #readText}, for a text file the user may have saved with a Windows editor in its "ANSI" encoding (v1
     * {@code questions.csv} saved by Excel): UTF-8 when it is valid UTF-8, otherwise read as Windows-1252 (logged
     * with the file name only, never its content).
     *
     * @throws IllegalArgumentException for an invalid path
     */
    void readLegacyText(String path, Consumer<Optional<String>> then);

    /**
     * The picture {@code path} ({@link #IMAGE_EXTENSIONS}, at most {@link #MAX_MEDIA_BYTES}), decoded to fit
     * {@code maxWidth} x {@code maxHeight}, natural proportions kept; empty when unusable (also: too many pixels).
     *
     * @throws IllegalArgumentException for an invalid path, extension or size
     */
    void image(String path, double maxWidth, double maxHeight, Consumer<Optional<Image>> then);

    /**
     * The sound {@code path} ({@link #SOUND_EXTENSIONS}, at most {@link #MAX_SOUND_BYTES}), loaded and ready to play
     * at the user's effects volume; empty when unusable (also: no codec). Sounds are stopped when the game ends.
     *
     * @throws IllegalArgumentException for an invalid path or extension
     */
    void sound(String path, Consumer<Optional<UserSound>> then);

    /** A sound of the user's files, loaded by {@link UserFiles#sound}. JavaFX thread. */
    interface UserSound {

        /** Plays the sound from its start (stopping it first if it is playing); nothing once the game has ended. */
        void play();

        /** Stops the sound. */
        void stop();
    }
}
