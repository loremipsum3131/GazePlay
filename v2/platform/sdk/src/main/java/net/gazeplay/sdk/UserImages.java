package net.gazeplay.sdk;

import javafx.scene.image.Image;

/**
 * Images chosen by the user for a purpose (for example the portraits shown in bubbles or creampie): the
 * images of {@code <files directory>/images/<folder>} (v1 {@code FILE_DIR}), or, when that folder is missing
 * or empty, the default images shipped with GazePlay. Same rule as v1 {@code Portrait.createImageLibrary}.
 * Read-only: the folder is never created nor modified.
 */
public interface UserImages {

    /** Number of images available (at least 1: the default images are never empty). */
    int count();

    /** Whether the images come from the user's folder (false: default images). */
    boolean fromUserFolder();

    /**
     * A random image (drawn with {@link GameContext#random()}), decoded to fill {@code width} x {@code height}
     * (at the screen's pixel density): a large photo never occupies more memory than what is displayed.
     * Never fails: an unusable file (corrupted, unsupported, too large) is skipped for the rest of the game
     * and a default image is used when no user image is usable. JavaFX thread; the next pictures are decoded
     * in the background, so only the first calls (or the first call at a new size) may wait for a decoding.
     */
    Image random(double width, double height);

    /**
     * Like {@link #random(double, double)}, but the picture keeps its natural proportions: it is decoded as large
     * as possible within {@code maxWidth} x {@code maxHeight}, and its width / height give its ratio (for games
     * that lay pictures out themselves, as v1 {@code AspectRatioImageRectangleUtil}).
     */
    Image randomFitting(double maxWidth, double maxHeight);
}
