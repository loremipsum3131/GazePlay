package net.gazeplay.core.session;

import javafx.scene.image.Image;
import net.gazeplay.sdk.Assets;

import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Game resources from the class path, cached (the most recently used images, {@value #CACHE_BYTES} bytes at most)
 * for the duration of one game session only, so that a game
 * never keeps its images in memory after it ends (v1 loaded the same images again and again: AUDIT §4).
 */
public final class ClasspathAssets implements Assets {

    /** Decoded images kept at most, in bytes (4 bytes per pixel): bounds the memory, whatever the image sizes. */
    static final long CACHE_BYTES = 128L * 1024 * 1024;

    private final ClassLoader loader;
    private final List<String> roots;
    /**
     * Most recently used images, at most {@link #CACHE_BYTES}: a game drawing from large picture sets (the 150
     * photos of whereisit's animals, full-screen winning cards) must not keep them all in memory for the whole
     * session. The image just requested is always kept.
     */
    private final java.util.LinkedHashMap<String, Image> images = new java.util.LinkedHashMap<>(16, 0.75f, true);
    private long cachedBytes;

    /**
     * Creates the assets of one session.
     *
     * @param roots resource folders searched in order, for example {@code games/bubbles-portrait/} then
     *              {@code games/bubbles/} (see {@link net.gazeplay.sdk.GameDescriptor#resourceRoots()})
     */
    public ClasspathAssets(ClassLoader loader, List<String> roots) {
        this.loader = Objects.requireNonNull(loader, "loader");
        if (roots.isEmpty()) {
            throw new IllegalArgumentException("At least one resource folder is needed");
        }
        this.roots = roots.stream().map(root -> root.endsWith("/") ? root : root + "/").toList();
    }

    /** Creates the assets of one session, from a single resource folder. */
    public ClasspathAssets(ClassLoader loader, String root) {
        this(loader, List.of(root));
    }

    @Override
    public Image image(String path) {
        return cached(path, () -> load(path, 0, 0));
    }

    @Override
    public Image image(String path, double width, double height) {
        return cached(path + "@" + width + "x" + height, () -> load(path, width, height));
    }

    private Image cached(String key, java.util.function.Supplier<Image> loader) {
        Image image = images.get(key);
        if (image != null) {
            return image;
        }
        image = loader.get();
        images.put(key, image);
        cachedBytes += bytes(image);
        var eldest = images.entrySet().iterator();
        while (cachedBytes > CACHE_BYTES && images.size() > 1) {
            Map.Entry<String, Image> entry = eldest.next();
            if (entry.getKey().equals(key)) {
                break;
            }
            cachedBytes -= bytes(entry.getValue());
            eldest.remove();
        }
        return image;
    }

    static long bytes(Image image) {
        return Math.round(image.getWidth()) * Math.round(image.getHeight()) * 4;
    }

    /** Bytes of the images kept decoded (for tests). */
    long cachedBytes() {
        return cachedBytes;
    }

    /** Whether the image {@code key} is kept decoded (for tests). */
    boolean isCached(String key) {
        return images.containsKey(key);
    }

    @Override
    public String url(String path) {
        return resource(path).toExternalForm();
    }

    private Image load(String path, double width, double height) {
        Image image = new Image(url(path), width, height, true, true, false);
        if (image.isError()) {
            throw new IllegalArgumentException("Cannot decode image " + roots.get(0) + path, image.getException());
        }
        return image;
    }

    private URL resource(String path) {
        if (path.startsWith("/") || path.contains("..")) {
            throw new IllegalArgumentException("Asset paths are relative to the game folder: " + path);
        }
        for (String root : roots) {
            URL url = loader.getResource(root + path);
            if (url != null) {
                return url;
            }
        }
        throw new IllegalArgumentException("Missing game resource " + roots.get(0) + path
            + (roots.size() > 1 ? " (also searched " + roots.subList(1, roots.size()) + ")" : ""));
    }

    /** Releases the cached images. */
    public void clear() {
        images.clear();
        cachedBytes = 0;
    }
}
