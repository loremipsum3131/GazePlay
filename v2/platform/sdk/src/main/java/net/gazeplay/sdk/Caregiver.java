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

    /** Allowed names suggested by {@link #saveImage}: letters, digits, spaces and {@code _ - . ( )}, 1 to 64. */
    Pattern SUGGESTED_NAME_PATTERN = Pattern.compile("[\\p{L}\\p{N} _().-]{1,64}");

    /** Largest picture {@link #saveImage} and {@link #print} accept, in pixels (4096 x 4096). */
    long MAX_IMAGE_PIXELS = 4096L * 4096L;

    /**
     * Opens the system's dialog to save a file, suggesting {@code suggestedName} (with {@code .png} added when
     * missing), and writes {@code image} as PNG exactly where the caregiver chose (v1 colors: "save the picture").
     * The pixels are copied at once; the PNG is encoded and written in the background, atomically (a temporary file
     * of the chosen folder, then a move). {@code onDone} receives, on the JavaFX thread and unless the game has
     * ended, whether the file was written: false when the caregiver cancels or the writing fails (logged with the
     * file name only). Nothing is written anywhere else.
     * <p>
     * Only from an {@link #onClick} action, as {@link #chooseImage}.
     *
     * @param title         title of the dialog (a text of the game)
     * @param suggestedName file name offered, {@link #SUGGESTED_NAME_PATTERN}
     * @throws IllegalArgumentException for an invalid name, or a picture empty or larger than
     *                                  {@link #MAX_IMAGE_PIXELS}
     * @throws IllegalStateException    when not called from an {@link #onClick} action
     */
    void saveImage(String title, String suggestedName, Image image, Consumer<Boolean> onDone);

    /** {@link #saveImage(String, String, Image, Consumer)} without being told the outcome. */
    default void saveImage(String title, String suggestedName, Image image) {
        saveImage(title, suggestedName, image, saved -> { });
    }

    /**
     * Prints {@code image} (v1 colors: "print"), scaled to fit the printable area of the page, natural proportions
     * kept. The printer is looked up in the background; then the system's print dialog opens over the game. That
     * dialog is <b>modal</b>: while it is open the JavaFX thread runs a nested event loop, so the game keeps running
     * behind it (animations, gaze targets) and the caregiver should pause the player. The page is then printed in the
     * background. {@code onDone} receives, on the JavaFX thread and unless the game has ended, whether the page was
     * sent to the printer: false without a printer, when the caregiver cancels, or when printing fails (logged).
     * <p>
     * Only from an {@link #onClick} action, as {@link #chooseImage}.
     *
     * @throws IllegalArgumentException for a picture empty or larger than {@link #MAX_IMAGE_PIXELS}
     * @throws IllegalStateException    when not called from an {@link #onClick} action
     */
    void print(Image image, Consumer<Boolean> onDone);

    /** {@link #print(Image, Consumer)} without being told the outcome. */
    default void print(Image image) {
        print(image, printed -> { });
    }

    /**
     * Prints what {@code node} shows now: a snapshot of it is taken at once (JavaFX thread), then printed as
     * {@link #print(Image, Consumer)} does. The live node is never handed to the printer, so the game may change it
     * meanwhile.
     *
     * @throws IllegalStateException when not called from an {@link #onClick} action
     */
    void print(Node node, Consumer<Boolean> onDone);

    /** {@link #print(Node, Consumer)} without being told the outcome. */
    default void print(Node node) {
        print(node, printed -> { });
    }

    /** Handle of a click registration; closing it stops the clicks. Closed automatically when the game ends. */
    interface ClickRegistration extends AutoCloseable {

        @Override
        void close();
    }
}
