package net.gazeplay.sdk;

import javafx.scene.image.Image;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Small texts and pictures a game keeps for the profile from one game to the next (v1 high scores of biboulejump and space), in
 * the profile's data folder ({@code <profile>/data/<game id>/<key>.txt}, ADR-0014). Reads and writes run in the
 * background, in call order (a load after a save reads what was saved), never on the JavaFX thread. A game must parse
 * what it reads defensively: the file may have been edited, truncated or written by another version.
 */
public interface GameStorage {

    /** Allowed keys: lower-case letters, digits, {@code _} and {@code -}, 1 to 64 characters. */
    Pattern KEY_PATTERN = Pattern.compile("[a-z0-9][a-z0-9_-]{0,63}");

    /** Allowed v1 folder and file names of {@link #loadV1Statistics}. */
    Pattern V1_NAME_PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");

    /** Longest text saved, in characters. */
    int MAX_CHARS = 64 * 1024;

    /** Allowed v1 setting keys of {@link #loadV1Image}: upper-case letters, digits and {@code _}. */
    Pattern V1_SETTING_PATTERN = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");

    /** Largest picture {@link #saveImage} keeps, in pixels (4096 x 4096). */
    long MAX_IMAGE_PIXELS = 4096L * 4096L;

    /** Largest picture file {@link #loadImage} and {@link #loadV1Image} read (16 MiB). */
    long MAX_IMAGE_BYTES = 16L * 1024 * 1024;

    /**
     * Reads the text saved under {@code key} and hands it to {@code then} on the JavaFX thread, unless the game has
     * ended meanwhile: empty when nothing was saved, or when the file cannot be read, is too large or is not valid
     * UTF-8 (logged; the game then starts afresh).
     *
     * @throws IllegalArgumentException for an invalid key
     */
    void load(String key, Consumer<Optional<String>> then);

    /**
     * Replaces the text saved under {@code key}, in the background and atomically (a crash never leaves half a
     * file). A save asked for before the game ends is completed even if the game ends meanwhile. Failures are logged.
     *
     * @throws IllegalArgumentException for an invalid key or a text longer than {@link #MAX_CHARS}
     */
    void save(String key, String text);

    /**
     * Reads, without ever changing it, a file v1 kept in the profile's statistics folder,
     * {@code <profile>/statistics/<folder>/<fileName>} (v1 {@code biboule-jump/highscores.dat},
     * {@code space-game/highscore.dat}), so that a ported game keeps what v1 recorded. Same rules as {@link #load}.
     *
     * @throws IllegalArgumentException when a name does not match {@link #V1_NAME_PATTERN}
     */
    void loadV1Statistics(String folder, String fileName, Consumer<Optional<String>> then);

    /**
     * Replaces the picture saved under {@code key} (v1 colors: the last picture chosen, {@code COLORS_DEFAULT_IMAGE}),
     * as a PNG file {@code <profile>/data/<game id>/<key>.png}: the pixels are copied at once (JavaFX thread), then
     * encoded and written in the background, atomically, in call order with the texts. Failures are logged. Without a
     * profile (tests), the picture is kept in memory for the game only.
     *
     * @throws IllegalArgumentException for an invalid key, or a picture empty, not loaded or larger than
     *                                  {@link #MAX_IMAGE_PIXELS}
     */
    void saveImage(String key, Image image);

    /**
     * Reads the picture saved under {@code key} with {@link #saveImage}, decoded in the background to fit
     * {@code maxWidth} x {@code maxHeight} (natural proportions kept), and hands it to {@code then} on the JavaFX
     * thread unless the game has ended: empty when nothing was saved or the file cannot be used (larger than
     * {@link #MAX_IMAGE_BYTES}, corrupted, too many pixels: logged).
     *
     * @throws IllegalArgumentException for an invalid key or size
     */
    void loadImage(String key, double maxWidth, double maxHeight, Consumer<Optional<Image>> then);

    /**
     * Reads, without ever changing anything, the picture a v1 setting of the profile points to (v1 colors:
     * {@code COLORS_DEFAULT_IMAGE}, the absolute path of a copy v1 made in {@code <profile>/data/colors/}), decoded as
     * {@link #loadImage} does. The picture is used only when it lies in the profile's data folder
     * ({@code <profile>/data/}, links refused), is a regular PNG, JPEG, GIF or BMP file of at most
     * {@link #MAX_IMAGE_BYTES}; anything else (missing setting, v1 default resource path, file elsewhere) gives
     * empty. The path itself is never logged.
     *
     * @param settingKey the v1 key in the profile's {@code GazePlay.properties}, {@link #V1_SETTING_PATTERN}
     * @throws IllegalArgumentException for an invalid key or size
     */
    void loadV1Image(String settingKey, double maxWidth, double maxHeight, Consumer<Optional<Image>> then);
}
