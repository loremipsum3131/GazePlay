package net.gazeplay.core.sing;

import net.gazeplay.core.files.ConfinedPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * The pictures of the videos of "Let's sing" (ADR-0017): downloaded once from YouTube's picture server
 * ({@link YouTubeLinks#thumbnailUrl}), kept in the profile's folder, {@code <profile>/data/chantons/<id>.jpg},
 * and read from there afterwards. Only made when the profile turned "Let's sing" on: creating it downloads
 * nothing, only {@link #thumbnail} does, for a video of the list.
 * <p>
 * A picture is at most {@link #MAX_BYTES}, a JPEG file (checked on its first bytes); one download is tried per
 * video and run, never again after a failure (the screen then keeps its drawn picture). Files are written and
 * read only once no link leads them out of the profile folder. Everything runs on one background thread.
 */
public final class SingThumbnails implements AutoCloseable {

    /** {@code hqdefault.jpg} (480 x 360) weighs about 40 KiB. */
    public static final int MAX_BYTES = 256 * 1024;
    /** Larger pictures are refused (a small file may still declare a huge picture to decode). */
    public static final int MAX_WIDTH = 1280;
    public static final int MAX_HEIGHT = 720;
    /** Folder of the pictures, under {@code <profile>/data/} (ADR-0014). */
    public static final String FOLDER = "chantons";

    private static final Logger log = LoggerFactory.getLogger(SingThumbnails.class);

    /** Downloads a picture: the network in the application, a fake in tests. */
    @FunctionalInterface
    public interface Fetcher {
        /**
         * The bytes at {@code uri}.
         *
         * @throws IOException when unavailable, or larger than {@code maxBytes}, or not an image
         */
        byte[] fetch(URI uri, int maxBytes) throws IOException;
    }

    private final Path profileFolder;
    private final Fetcher fetcher;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "gazeplay-sing-thumbnails");
        thread.setDaemon(true);
        return thread;
    });
    /** Videos whose download was tried in this run (worker thread only). */
    private final Set<String> tried = new HashSet<>();

    /** @param profileFolder the folder of the profile in use */
    public SingThumbnails(Path profileFolder, Fetcher fetcher) {
        this.profileFolder = profileFolder;
        this.fetcher = fetcher;
    }

    /** {@code <profile>/data/chantons}. */
    public static Path folder(Path profileFolder) {
        return profileFolder.resolve("data").resolve(FOLDER);
    }

    /** The picture of {@code id}, read or downloaded in the background; empty when there is none. */
    public CompletableFuture<Optional<Path>> thumbnail(String id) {
        if (!YouTubeLinks.isVideoId(id)) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        try {
            return CompletableFuture.supplyAsync(() -> load(id), worker);
        } catch (RejectedExecutionException e) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }

    /** The cached picture of {@code id}, else downloaded and kept. Worker thread. */
    Optional<Path> load(String id) {
        Path file = folder(profileFolder).resolve(id + ".jpg");
        try {
            ConfinedPaths.requireNoLinkBelow(profileFolder, file);
            if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                if (Files.size(file) <= MAX_BYTES && isAcceptable(Files.readAllBytes(file))) {
                    return Optional.of(file);
                }
                // Changed since it was written: never shown, downloaded again below.
                log.warn("A cached picture of a video was refused");
                Files.delete(file);
            }
            if (!tried.add(id)) {
                return Optional.empty();
            }
            byte[] picture = fetcher.fetch(YouTubeLinks.thumbnailUrl(id), MAX_BYTES);
            if (picture.length > MAX_BYTES || !isAcceptable(picture)) {
                log.warn("Picture of a video ignored: not a JPEG file of at most {} bytes and {} x {} pixels",
                    MAX_BYTES, MAX_WIDTH, MAX_HEIGHT);
                return Optional.empty();
            }
            store(file, picture);
            return Optional.of(file);
        } catch (IOException | RuntimeException e) {
            // The class only: a message may hold a path, which holds the profile's name.
            // Neither the video (what the player watches) nor a path (the profile's name): the class only.
            log.warn("No picture for a video: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private void store(Path file, byte[] picture) throws IOException {
        Path folder = file.getParent();
        Files.createDirectories(folder);
        // Again once created: a link put in the meantime must not lead the write out of the profile folder.
        ConfinedPaths.requireNoLinkBelow(profileFolder, file);
        Path temporary = Files.createTempFile(folder, ".thumbnail", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temporary)) {
                out.write(picture);
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** JPEG files start with SOI and a marker: {@code FF D8 FF}. */
    static boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
    }

    /** A JPEG file whose frame header declares at most {@link #MAX_WIDTH} x {@link #MAX_HEIGHT} pixels. */
    static boolean isAcceptable(byte[] bytes) {
        if (!isJpeg(bytes)) {
            return false;
        }
        int[] size = jpegSize(bytes);
        return size != null && size[0] > 0 && size[1] > 0 && size[0] <= MAX_WIDTH && size[1] <= MAX_HEIGHT;
    }

    /**
     * The width and height of the first frame header (SOF0 to SOF15, except DHT, JPG and DAC) of a JPEG file, or
     * null when there is none before the image data or the file is cut.
     */
    static int[] jpegSize(byte[] bytes) {
        int i = 2;
        while (i + 3 < bytes.length) {
            if ((bytes[i] & 0xFF) != 0xFF) {
                return null;
            }
            int marker = bytes[i + 1] & 0xFF;
            if (marker == 0xFF) {
                i++; // fill byte
                continue;
            }
            if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD8)) {
                i += 2; // no length
                continue;
            }
            if (marker == 0xD9 || marker == 0xDA) {
                return null; // end of image, or image data before any frame header
            }
            int length = ((bytes[i + 2] & 0xFF) << 8) | (bytes[i + 3] & 0xFF);
            if (length < 2) {
                return null;
            }
            boolean frame = marker >= 0xC0 && marker <= 0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC;
            if (frame) {
                if (i + 8 >= bytes.length || length < 7) {
                    return null;
                }
                int height = ((bytes[i + 5] & 0xFF) << 8) | (bytes[i + 6] & 0xFF);
                int width = ((bytes[i + 7] & 0xFF) << 8) | (bytes[i + 8] & 0xFF);
                return new int[] {width, height};
            }
            i += 2 + length;
        }
        return null;
    }

    /**
     * Deletes the pictures kept for the profile ("Let's sing" turned off), after the download in progress, then
     * stops: no picture is read or downloaded afterwards. Only plain files named as this class names them, in the
     * folder of the profile, are deleted; a link is never followed.
     */
    public CompletableFuture<Void> clearAndClose() {
        CompletableFuture<Void> done = new CompletableFuture<>();
        try {
            worker.execute(() -> {
                try {
                    clear(profileFolder);
                    done.complete(null);
                } catch (IOException | RuntimeException e) {
                    log.warn("Pictures of Let's sing not deleted: {}", e.getClass().getSimpleName());
                    done.completeExceptionally(e);
                }
            });
        } catch (RejectedExecutionException e) {
            done.completeExceptionally(e);
        }
        worker.shutdown();
        return done;
    }

    /** Deletes {@code <profile>/data/chantons/<id>.jpg} and leftover temporary files, then the folder if empty. */
    static void clear(Path profileFolder) throws IOException {
        Path folder = folder(profileFolder);
        ConfinedPaths.requireNoLinkBelow(profileFolder, folder);
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try (java.util.stream.Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                String name = file.getFileName().toString();
                boolean ours = (name.endsWith(".jpg") && YouTubeLinks.isVideoId(name.substring(0, name.length() - 4)))
                    || (name.startsWith(".thumbnail") && name.endsWith(".tmp"));
                if (ours && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    Files.delete(file);
                }
            }
        }
        try (java.util.stream.Stream<Path> left = Files.list(folder)) {
            if (left.findAny().isEmpty()) {
                Files.delete(folder);
            }
        }
    }

    /** Stops the downloads in progress; no other starts. */
    @Override
    public void close() {
        worker.shutdownNow();
    }
}
