package net.gazeplay.core.session;

import javafx.scene.image.Image;
import net.gazeplay.sdk.Assets;

import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Game resources from the class path, cached (the {@value #CACHE_SIZE} most recently used images) for the
 * duration of one game session only, so that a game
 * never keeps its images in memory after it ends (v1 loaded the same images again and again: AUDIT §4).
 */
public final class ClasspathAssets implements Assets {

    /** Images kept decoded at most. */
    static final int CACHE_SIZE = 64;

    private final ClassLoader loader;
    private final List<String> roots;
    /**
     * Most recently used images (bounded: a game drawing from large picture sets, such as the 150 photos of
     * whereisit's animals, must not keep them all in memory for the whole session).
     */
    private final Map<String, Image> images = new java.util.LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Image> eldest) {
            return size() > CACHE_SIZE;
        }
    };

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
    }
}
