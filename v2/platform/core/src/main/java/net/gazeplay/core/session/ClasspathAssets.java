package net.gazeplay.core.session;

import javafx.scene.image.Image;
import net.gazeplay.sdk.Assets;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Game resources from the class path, cached for the duration of one game session only, so that a game
 * never keeps its images in memory after it ends (v1 loaded the same images again and again: AUDIT §4).
 */
public final class ClasspathAssets implements Assets {

    private final ClassLoader loader;
    private final String root;
    private final Map<String, Image> images = new HashMap<>();

    /**
     * Creates the assets of one session.
     *
     * @param root resource folder of the game, for example {@code games/bubbles/}
     */
    public ClasspathAssets(ClassLoader loader, String root) {
        this.loader = Objects.requireNonNull(loader, "loader");
        this.root = root.endsWith("/") ? root : root + "/";
    }

    @Override
    public Image image(String path) {
        return images.computeIfAbsent(path, p -> load(p, 0, 0));
    }

    @Override
    public Image image(String path, double width, double height) {
        return images.computeIfAbsent(path + "@" + width + "x" + height, key -> load(path, width, height));
    }

    @Override
    public String url(String path) {
        return resource(path).toExternalForm();
    }

    private Image load(String path, double width, double height) {
        Image image = new Image(url(path), width, height, true, true, false);
        if (image.isError()) {
            throw new IllegalArgumentException("Cannot decode image " + root + path, image.getException());
        }
        return image;
    }

    private URL resource(String path) {
        if (path.startsWith("/") || path.contains("..")) {
            throw new IllegalArgumentException("Asset paths are relative to the game folder: " + path);
        }
        URL url = loader.getResource(root + path);
        if (url == null) {
            throw new IllegalArgumentException("Missing game resource " + root + path);
        }
        return url;
    }

    /** Releases the cached images. */
    public void clear() {
        images.clear();
    }
}
