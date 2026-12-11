package net.gazeplay.sdk;

import javafx.scene.image.Image;

/**
 * Resources of the game, under {@code src/main/resources/games/<id>/} of its module. Images are cached
 * for the duration of the game and released when it ends.
 */
public interface Assets {

    /** Image at {@code path} (for example {@code "images/bubble.png"}), at its natural size. */
    Image image(String path);

    /** Image at {@code path}, decoded to fit {@code width} x {@code height} (saves memory for large files). */
    Image image(String path, double width, double height);

    /** URL of a media file (sound, video), for {@code javafx.scene.media.Media}. */
    String url(String path);
}
