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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.random.RandomGenerator;

/**
 * {@link UserImages} of one game session. Never fails: an image that cannot be used (corrupted, unsupported,
 * too large to decode safely) is excluded for the rest of the session and replaced by a default image.
 * <p>
 * Pictures are decoded ahead of time on background threads: the draws are made on the JavaFX thread, in
 * order (replayable with the session seed), and the next {@value #LOOKAHEAD} drawn pictures are decoded while
 * the game plays, so that a large photo never freezes the gaze feedback. Only the first requests of a game,
 * or of a new size, may wait for a decoding.
 */
public final class UserImageLibrary implements UserImages {

    /** Larger images are refused: decoding them could exhaust memory before downscaling (~4 bytes/pixel). */
    static final long MAX_PIXELS = 50_000_000L;
    /** Animated pictures with more frames are refused: JavaFX decodes every frame. */
    static final int MAX_FRAMES = 300;
    /** Pictures drawn and decoded in advance. */
    static final int LOOKAHEAD = 4;
    private static final Logger log = LoggerFactory.getLogger(UserImageLibrary.class);
    private static final int CACHE_SIZE = 16;
    private static final int DECODING_THREADS = 2;
    private static final int MAX_SIZES = 4;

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
    /**
     * Pictures drawn ahead, per requested size: a game asking for several sizes (divisor: one per level) keeps
     * decoding ahead for each of them instead of starting over, and waiting, at every change of size.
     */
    private final Map<Size, Deque<Pending>> ahead = new LinkedHashMap<>(4, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Size, Deque<Pending>> eldest) {
            if (size() > MAX_SIZES) {
                eldest.getValue().forEach(pending -> pending.image().cancel(true));
                return true;
            }
            return false;
        }
    };
    private ExecutorService decoder;
    private boolean closed;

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
        return random(width, height, false);
    }

    @Override
    public Image randomFitting(double maxWidth, double maxHeight) {
        return random(maxWidth, maxHeight, true);
    }

    private Image random(double width, double height, boolean keepRatio) {
        // A size of 0 would mean "natural size" to JavaFX: a huge photo decoded at full resolution.
        double w = Math.max(1, width);
        double h = Math.max(1, height);
        // Decoded for the screen's pixel density, so that portraits stay sharp on HiDPI screens.
        double scale = Math.max(1, Screen.getPrimary().getOutputScaleX());
        Size size = new Size(w * scale, h * scale, keepRatio);
        Deque<Pending> queue = ahead.computeIfAbsent(size, s -> new ArrayDeque<>());
        while (true) {
            fill(size, queue);
            Pending next = queue.pollFirst();
            if (next == null) {
                break; // no usable user image left
            }
            Image image = await(next);
            fill(size, queue); // keeps decoding ahead while the game uses this picture
            if (image != null) {
                cache.put(next.key(), image);
                return image;
            }
            unusable.add(next.url().toExternalForm());
            // Drawn pictures of the same file are now useless.
            ahead.values().forEach(pendings -> pendings.removeIf(
                pending -> pending.url().toExternalForm().equals(next.url().toExternalForm())));
        }
        // Every user image failed: default images (always decodable, shipped with GazePlay), decoded here.
        List<URL> defaults = UserImageFiles.defaultUrls();
        URL url = defaults.get(random.nextInt(defaults.size()));
        Image image = cache.computeIfAbsent(key(url, size), key -> decode(url, size));
        if (image == null) {
            throw new IllegalStateException("The default images of GazePlay cannot be decoded");
        }
        return image;
    }

    /** Draws pictures until {@link #LOOKAHEAD} are decoded or being decoded. JavaFX thread. */
    private void fill(Size size, Deque<Pending> queue) {
        while (queue.size() < LOOKAHEAD && !closed) {
            List<URL> candidates = new ArrayList<>();
            for (URL url : files.urls()) {
                if (!unusable.contains(url.toExternalForm())) {
                    candidates.add(url);
                }
            }
            if (candidates.isEmpty()) {
                return;
            }
            URL url = candidates.get(random.nextInt(candidates.size()));
            String key = key(url, size);
            Image cached = cache.get(key);
            Future<Image> image = cached != null ? CompletableFuture.completedFuture(cached)
                : decoder().submit(() -> decode(url, size));
            queue.addLast(new Pending(url, key, size, image));
        }
    }

    private static Image await(Pending pending) {
        try {
            return pending.image().get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (ExecutionException | CancellationException e) {
            log.warn("Cannot decode {}: ignored", fileName(pending.url()), e);
            return null;
        }
    }

    private ExecutorService decoder() {
        if (decoder == null) {
            AtomicInteger count = new AtomicInteger();
            decoder = Executors.newFixedThreadPool(DECODING_THREADS, task -> {
                Thread thread = new Thread(task, "gazeplay-user-images-" + count.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            });
        }
        return decoder;
    }

    private static String key(URL url, Size size) {
        return url.toExternalForm() + "@" + size.width() + "x" + size.height() + (size.keepRatio() ? "r" : "");
    }

    /**
     * Decodes a picture chosen by the user as large as possible within {@code maxWidth} x {@code maxHeight}, natural
     * proportions kept, with the same safety checks as the library (pixels, frames, readable headers); null when it
     * cannot be used (logged with its file name only). Blocking: never on the JavaFX thread.
     */
    public static Image decodeFitting(URL url, double maxWidth, double maxHeight) {
        return decode(url, new Size(maxWidth, maxHeight, true));
    }

    /**
     * Decodes a picture already read ({@code name}: its file name, for the logs), to fit {@code maxWidth} x
     * {@code maxHeight}, natural proportions kept: the headers checked and the pixels decoded from the same bytes, so
     * that the file cannot change in between. Null when it cannot be used. Any thread.
     */
    public static Image decodeFitting(byte[] bytes, String name, double maxWidth, double maxHeight) {
        if (tooLarge(() -> new java.io.ByteArrayInputStream(bytes))) {
            log.warn("Image {} cannot be decoded safely (unreadable header, more than {} pixels or {} frames): ignored",
                name, MAX_PIXELS, MAX_FRAMES);
            return null;
        }
        try {
            Image image = new Image(new java.io.ByteArrayInputStream(bytes), maxWidth, maxHeight, true, true);
            if (image.isError()) {
                log.warn("Cannot decode {}: ignored", name);
                return null;
            }
            return image;
        } catch (RuntimeException | OutOfMemoryError e) {
            log.warn("Cannot decode {}: {}", name, e.getClass().getSimpleName());
            return null;
        }
    }

    /** Decodes one picture; null when it cannot be used. Any thread (JavaFX images may be created off it). */
    private static Image decode(URL url, Size size) {
        if (tooLarge(url)) {
            log.warn("Image {} cannot be decoded safely (unreadable header, more than {} pixels or {} frames): ignored",
                fileName(url), MAX_PIXELS, MAX_FRAMES);
            return null;
        }
        try {
            // random(): stretched over the area, as v1 ImagePattern did; randomFitting(): natural ratio kept.
            Image image = new Image(url.toExternalForm(), size.width(), size.height(), size.keepRatio(), true, false);
            if (image.isError()) {
                log.warn("Cannot decode {}: ignored", fileName(url), image.getException());
                return null;
            }
            return image;
        } catch (RuntimeException | OutOfMemoryError e) {
            log.warn("Cannot decode {}: ignored", fileName(url), e);
            return null;
        }
    }

    /** Only the file name in the logs: full paths name the user (and often the child) and logs get shared. */
    static String fileName(URL url) {
        String path = url.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /**
     * Whether the image must not be decoded, from its headers only: too many pixels, too many frames (an
     * animated GIF of thousands of frames), or headers that cannot be read (fail closed: every accepted format,
     * JPEG, PNG, GIF and BMP, is readable by ImageIO).
     */
    static boolean tooLarge(URL url) {
        return tooLarge(url::openStream);
    }

    /** {@link #tooLarge(URL)} for the bytes {@code source} opens. */
    private static boolean tooLarge(Source source) {
        try (InputStream input = source.open(); ImageInputStream stream = ImageIO.createImageInputStream(input)) {
            Iterator<ImageReader> readers = stream == null ? null : ImageIO.getImageReaders(stream);
            if (readers == null || !readers.hasNext()) {
                return true;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, false, true);
                int frames = reader.getNumImages(true);
                if (frames < 1 || frames > MAX_FRAMES) {
                    return true;
                }
                for (int i = 0; i < frames; i++) {
                    if ((long) reader.getWidth(i) * reader.getHeight(i) > MAX_PIXELS) {
                        return true;
                    }
                }
                return false;
            } finally {
                reader.dispose();
            }
        } catch (java.io.IOException | RuntimeException e) {
            return true;
        }
    }

    /** Stops the background decoding and releases the decoded images. The library is unusable afterwards. */
    public void close() {
        closed = true;
        ahead.values().forEach(pendings -> pendings.forEach(pending -> pending.image().cancel(true)));
        ahead.clear();
        if (decoder != null) {
            decoder.shutdownNow();
        }
        cache.clear();
    }

    private record Size(double width, double height, boolean keepRatio) {
    }

    /** Opens the bytes of a picture. */
    @FunctionalInterface
    private interface Source {
        InputStream open() throws java.io.IOException;
    }

    private record Pending(URL url, String key, Size size, Future<Image> image) {
    }
}
