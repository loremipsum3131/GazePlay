package net.gazeplay.core.data;

import net.gazeplay.core.files.ConfinedPaths;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.GameStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Data the games keep for one profile (ADR-0014): {@code <profile>/data/<game id>/<key>.txt}, UTF-8 text written
 * atomically, the folder where v1 kept the user data of its games ({@code GazePlayDirectories.getUserDataFolder}:
 * {@code ~/GazePlay/data} for the default profile, {@code ~/GazePlay/profiles/<name>/data} otherwise). Also reads,
 * without ever writing them, the files v1 games kept in the profile's statistics folder (high scores).
 * <p>
 * Every read and write runs on one background thread, in call order: a load asked after a save reads what was
 * saved, even from the next game. Every path is confined to the profile folder: no part of it below the profile
 * folder may be a link (the profile folder itself may be, as in v1). Corrupt, too large or unreadable files read as
 * nothing. {@link #close()} waits for the pending writes.
 */
public final class GameDataStore implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(GameDataStore.class);
    /** Largest file read: the longest text saved ({@link GameStorage#MAX_CHARS}) in UTF-8, at most 4 bytes each. */
    static final long MAX_FILE_BYTES = 4L * GameStorage.MAX_CHARS;
    static final String DATA_FOLDER = "data";
    static final String STATISTICS_FOLDER = "statistics";
    private static final long CLOSE_TIMEOUT_SECONDS = 10;

    private final Path profile;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "gazeplay-game-data");
        // Not a daemon: a high score saved while the application exits is still written; close() waits for it.
        thread.setDaemon(false);
        return thread;
    });

    /** Data of the profile whose folder is {@code profileDirectory} ({@code ~/GazePlay} for the default profile). */
    public GameDataStore(Path profileDirectory) {
        this.profile = profileDirectory.toAbsolutePath().normalize();
    }

    /** The text saved by game {@code gameId} under {@code key}, empty when there is none or it cannot be used. */
    public CompletableFuture<Optional<String>> load(String gameId, String key) {
        Path file = dataFile(gameId, key);
        return submit(() -> read(file));
    }

    /** Replaces the text of game {@code gameId} under {@code key}; failures are logged. */
    public CompletableFuture<Void> save(String gameId, String key, String text) {
        Path file = dataFile(gameId, key);
        Objects.requireNonNull(text, "text");
        if (text.length() > GameStorage.MAX_CHARS) {
            throw new IllegalArgumentException("Text longer than " + GameStorage.MAX_CHARS + " characters");
        }
        CompletableFuture<Void> done = submit(() -> {
            write(file, text);
            return null;
        });
        return done.whenComplete((ignored, failure) -> {
            if (failure != null) {
                log.error("Cannot save the data {} of game {}", key, gameId, failure);
            }
        });
    }

    /** A v1 file of the profile's statistics folder, {@code statistics/<folder>/<fileName>}, read only. */
    public CompletableFuture<Optional<String>> loadV1Statistics(String folder, String fileName) {
        checkV1Name(folder);
        checkV1Name(fileName);
        Path file = profile.resolve(STATISTICS_FOLDER).resolve(folder).resolve(fileName);
        return submit(() -> read(file));
    }

    /** {@code <profile>/data/<gameId>/<key>.txt}, after checking the names. */
    Path dataFile(String gameId, String key) {
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(key, "key");
        if (!GameDescriptor.ID_PATTERN.matcher(gameId).matches()) {
            throw new IllegalArgumentException("Invalid game id: " + gameId);
        }
        if (!GameStorage.KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid key (" + GameStorage.KEY_PATTERN + "): " + key);
        }
        return profile.resolve(DATA_FOLDER).resolve(gameId).resolve(key + ".txt");
    }

    private static void checkV1Name(String name) {
        Objects.requireNonNull(name, "name");
        if (!GameStorage.V1_NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid v1 name (" + GameStorage.V1_NAME_PATTERN + "): " + name);
        }
    }

    private <T> CompletableFuture<T> submit(java.util.concurrent.Callable<T> task) {
        CompletableFuture<T> result = new CompletableFuture<>();
        try {
            worker.execute(() -> {
                try {
                    result.complete(task.call());
                } catch (Exception | Error e) {
                    result.completeExceptionally(e);
                }
            });
        } catch (RejectedExecutionException e) {
            result.completeExceptionally(e);
        }
        return result;
    }

    /** The text of {@code file}; empty when it does not exist or cannot be used (logged, without the full path). */
    private Optional<String> read(Path file) {
        try {
            ConfinedPaths.requireNoLinkBelow(profile, file);
            BasicFileAttributes attributes;
            try {
                attributes = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            } catch (NoSuchFileException e) {
                return Optional.empty();
            }
            if (!attributes.isRegularFile()) {
                log.warn("Game data {} ignored: not a regular file", file.getFileName());
                return Optional.empty();
            }
            if (attributes.size() > MAX_FILE_BYTES) {
                log.warn("Game data {} ignored: {} bytes, more than {}", file.getFileName(), attributes.size(),
                    MAX_FILE_BYTES);
                return Optional.empty();
            }
            byte[] bytes;
            try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                // Bounded even if the file grew after its size was read.
                bytes = in.readNBytes((int) MAX_FILE_BYTES + 1);
            }
            if (bytes.length > MAX_FILE_BYTES) {
                log.warn("Game data {} ignored: larger than {} bytes", file.getFileName(), MAX_FILE_BYTES);
                return Optional.empty();
            }
            // Malformed UTF-8 is a corrupt file, not silently replaced.
            String text = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
            return Optional.of(text);
        } catch (CharacterCodingException e) {
            log.warn("Game data {} ignored: not UTF-8 text", file.getFileName());
            return Optional.empty();
        } catch (IOException | RuntimeException e) {
            log.warn("Game data {} not read: {}", file.getFileName(), e.getMessage());
            return Optional.empty();
        }
    }

    /** Writes {@code text} to a temporary file of the same folder, then moves it over {@code file}. */
    private void write(Path file, String text) throws IOException {
        Path folder = file.getParent();
        ConfinedPaths.requireNoLinkBelow(profile, file);
        Files.createDirectories(folder);
        // Checked again once created: a link put there meanwhile is never written through.
        ConfinedPaths.requireNoLinkBelow(profile, file);
        if (Files.isSymbolicLink(file) || (Files.exists(file, LinkOption.NOFOLLOW_LINKS)
            && !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))) {
            throw new IOException("Not a regular file: " + file.getFileName());
        }
        Path temporary = Files.createTempFile(folder, ".data-", ".tmp");
        try {
            try (Writer out = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                out.write(text);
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

    /**
     * Refuses new reads and writes; the pending ones complete on the background thread, which then ends. Does not
     * wait (JavaFX thread: change of profile).
     */
    public void closeLater() {
        worker.shutdown();
    }

    /** Waits for the pending writes (at most a few seconds), then stops the thread. */
    @Override
    public void close() {
        worker.shutdown();
        try {
            if (!worker.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("Game data still being written after {} s", CLOSE_TIMEOUT_SECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
