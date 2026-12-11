package net.gazeplay.core.media;

import javafx.scene.image.Image;
import javafx.stage.Screen;
import net.gazeplay.sdk.UserImages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * {@link UserImages} of one game session. Never fails: an image that cannot be used (corrupted, unsupported,
 * too large to decode safely) is excluded for the rest of the session and replaced by a default image.
 */
public final class UserImageLibrary implements UserImages {

    /** Larger images are refused: decoding them could exhaust memory before downscaling (~4 bytes/pixel). */
    static final long MAX_PIXELS = 50_000_000L;
    private static final Logger log = LoggerFactory.getLogger(UserImageLibrary.class);
    private static final int CACHE_SIZE = 16;

    private final UserImageFiles files;
    private final RandomGenerator random;
    /** External forms (never URL objects: URL.equals may resolve host names over the network). */
    private final Set<String> unusable = new HashSet<>();
    private final Map<String, Image> cache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Image> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    public UserImageLibrary(UserImageFiles files, RandomGenerator random) {
        this.files = files;
        this.random = random;
    }

    @Override
    public int count() {
        return files.urls().size();
    }

    @Override
    public boolean fromUserFolder() {
        return files.fromUserFolder();
    }

    @Override
    public Image random(double width, double height) {
        List<URL> candidates = new ArrayList<>();
        for (URL url : files.urls()) {
            if (!unusable.contains(url.toExternalForm())) {
                candidates.add(url);
            }
        }
        while (!candidates.isEmpty()) {
            int index = random.nextInt(candidates.size());
            URL url = candidates.get(index);
            Image image = load(url, width, height);
            if (image != null) {
                return image;
            }
            unusable.add(url.toExternalForm());
            candidates.remove(index);
        }
        // Every user image failed: default images (always decodable, shipped with GazePlay).
        List<URL> defaults = UserImageFiles.defaultUrls();
        Image image = load(defaults.get(random.nextInt(defaults.size())), width, height);
        if (image == null) {
            throw new IllegalStateException("The default images of GazePlay cannot be decoded");
        }
        return image;
    }

    private Image load(URL url, double width, double height) {
        // Decoded for the screen's pixel density, so that portraits stay sharp on HiDPI screens.
        double scale = Math.max(1, Screen.getPrimary().getOutputScaleX());
        String key = url + "@" + width + "x" + height;
        Image cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        if (tooLarge(url)) {
            log.warn("Image {} is too large to be decoded safely (more than {} pixels): ignored", url, MAX_PIXELS);
            return null;
        }
        try {
            // Not ratio-preserving: the image fills a width x height area, as v1 stretched it.
            Image image = new Image(url.toExternalForm(), width * scale, height * scale, false, true, false);
            if (image.isError()) {
                log.warn("Cannot decode {}: ignored", url, image.getException());
                return null;
            }
            cache.put(key, image);
            return image;
        } catch (RuntimeException | OutOfMemoryError e) {
            log.warn("Cannot decode {}: ignored", url, e);
            return null;
        }
    }

    /** Reads the image size from its header only, without decoding the pixels. */
    static boolean tooLarge(URL url) {
        try (InputStream input = url.openStream(); ImageInputStream stream = ImageIO.createImageInputStream(input)) {
            Iterator<ImageReader> readers = stream == null ? null : ImageIO.getImageReaders(stream);
            if (readers == null || !readers.hasNext()) {
                return false; // unknown format: JavaFX will report it as an error
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                return (long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS;
            } finally {
                reader.dispose();
            }
        } catch (java.io.IOException | RuntimeException e) {
            return false; // unreadable header: JavaFX will report it as an error
        }
    }

    /** Releases the decoded images. */
    public void clear() {
        cache.clear();
    }
}
