package net.gazeplay.sdk;

import javafx.scene.Node;
import javafx.scene.image.Image;

import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Actions of the caregiver, by click: never by the gaze of the player. For the v1 buttons that worked by click only
 * (colors: load an image; pianosight: open a MIDI file; colorblend: choose a colour at once). The player never needs
 * them: a game must stay playable by gaze alone.
 * <p>
 * When the profile says that the pointer is driven by the gaze through a program that also clicks
 * ({@code GAZE_DRIVEN_CURSOR}: TD Control, Eye Control), its clicks are the player's fixations: they are ignored,
 * as on the tiles of the menu. Registrations are released when the game ends.
 */
public interface Caregiver {

    /** Allowed file extensions of {@link #chooseFile}: lower-case letters and digits. */
    Pattern EXTENSION_PATTERN = Pattern.compile("[a-z0-9]{1,8}");

    /** Largest file {@link #chooseFile} reads: larger files are refused. */
    long MAX_FILE_BYTES = 16L * 1024 * 1024;

    /**
     * Calls {@code action} when {@code node} is clicked with the primary button of the pointer (press and release
     * on the node, without moving). Clicks within 400 ms after the game started are ignored (the second click of a
     * double click on the variant screen), as are all clicks with {@code GAZE_DRIVEN_CURSOR}. A disabled node
     * receives no click.
     */
    ClickRegistration onClick(Node node, Runnable action);

    /**
     * Opens the system's file dialog to choose a picture (JPEG, PNG, GIF, BMP) and hands it to {@code onChosen},
     * decoded in the background to fit {@code maxWidth} x {@code maxHeight} (natural proportions kept), on the
     * JavaFX thread, unless the game has ended. Nothing is called when the caregiver cancels, or when the file
     * cannot be used (unreadable, corrupted, too large: logged). The file is only read, never copied nor kept.
     * <p>
     * Only from an {@link #onClick} action: a dialog the player opened by gaze could not be closed by gaze.
     *
     * @param title title of the dialog (a text of the game, {@link Translations#text})
     * @throws IllegalStateException when not called from an {@link #onClick} action
     */
    void chooseImage(String title, double maxWidth, double maxHeight, Consumer<Image> onChosen);

    /**
     * Opens the system's file dialog to choose a file with one of {@code extensions} (for example {@code "mid"},
     * {@code "midi"}), read in the background and handed to {@code onChosen} on the JavaFX thread, unless the game
     * has ended. Nothing is called when the caregiver cancels, or when the file cannot be read or is larger than
     * {@link #MAX_FILE_BYTES} (logged). The file is only read, never copied nor kept.
     * <p>
     * Only from an {@link #onClick} action, as {@link #chooseImage}.
     *
     * @param title       title of the dialog
     * @param filterName  name of the file type shown in the dialog (for example "MIDI")
     * @param extensions  accepted extensions, without dot ({@link #EXTENSION_PATTERN}), at least one
     * @throws IllegalArgumentException for an invalid extension
     * @throws IllegalStateException    when not called from an {@link #onClick} action
     */
    void chooseFile(String title, String filterName, List<String> extensions, Consumer<byte[]> onChosen);

    /** Handle of a click registration; closing it stops the clicks. Closed automatically when the game ends. */
    interface ClickRegistration extends AutoCloseable {

        @Override
        void close();
    }
}
