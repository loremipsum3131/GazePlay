package net.gazeplay.sdk;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Small texts a game keeps for the profile from one game to the next (v1 high scores of biboulejump and space), in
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
}
