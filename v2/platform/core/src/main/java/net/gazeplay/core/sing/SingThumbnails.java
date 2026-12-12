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
                long size = Files.size(file);
                if (size > 0 && size <= MAX_BYTES) {
                    return Optional.of(file);
                }
            }
            if (!tried.add(id)) {
                return Optional.empty();
            }
            byte[] picture = fetcher.fetch(YouTubeLinks.thumbnailUrl(id), MAX_BYTES);
            if (picture.length == 0 || picture.length > MAX_BYTES || !isJpeg(picture)) {
                log.warn("Picture of the video {} ignored: not a JPEG file of at most {} bytes", id, MAX_BYTES);
                return Optional.empty();
            }
            store(file, picture);
            return Optional.of(file);
        } catch (IOException | RuntimeException e) {
            log.warn("No picture for the video {}: {}", id, e.toString());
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

    /** Stops the downloads in progress; no other starts. */
    @Override
    public void close() {
        worker.shutdownNow();
    }
}
