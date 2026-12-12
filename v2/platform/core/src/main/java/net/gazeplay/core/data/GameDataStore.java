package net.gazeplay.core.data;

import javafx.scene.image.Image;
import net.gazeplay.core.files.ConfinedPaths;
import net.gazeplay.core.media.PngImages;
import net.gazeplay.core.media.UserImageLibrary;
import net.gazeplay.core.settings.LegacySettingsReader;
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
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Data the games keep for one profile (ADR-0014): {@code <profile>/data/<game id>/<key>.txt}, UTF-8 text written
 * atomically, and {@code <key>.png} pictures, the folder where v1 kept the user data of its games ({@code GazePlayDirectories.getUserDataFolder}:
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
    static final String SETTINGS_FILE = "GazePlay.properties";
    static final String TEXT_SUFFIX = ".txt";
    static final String IMAGE_SUFFIX = ".png";
    /** Extensions of the pictures read. */
    static final List<String> IMAGE_EXTENSIONS = List.of("png", "jpg", "jpeg", "gif", "bmp");
    /** A settings file larger than this is not read for a picture. */
    private static final long MAX_SETTINGS_BYTES = 1024L * 1024;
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

    /**
     * Replaces the picture of game {@code gameId} under {@code key}, {@code <profile>/data/<gameId>/<key>.png},
     * atomically; failures are logged.
     */
    public CompletableFuture<Void> saveImage(String gameId, String key, PngImages.Pixels pixels) {
        Path file = dataFile(gameId, key, IMAGE_SUFFIX);
        Objects.requireNonNull(pixels, "pixels");
        CompletableFuture<Void> done = submit(() -> {
            prepareWrite(file);
            PngImages.writeAtomically(pixels, file);
            return null;
        });
        return done.whenComplete((ignored, failure) -> {
            if (failure != null) {
                log.error("Cannot save the picture {} of game {}", key, gameId, failure);
            }
        });
    }

    /** The picture of game {@code gameId} under {@code key}, decoded to fit; empty when none or unusable. */
    public CompletableFuture<Optional<Image>> loadImage(String gameId, String key, double maxWidth,
                                                        double maxHeight) {
        Path file = dataFile(gameId, key, IMAGE_SUFFIX);
        checkSize(maxWidth, maxHeight);
        return submit(() -> readImage(profile, file, maxWidth, maxHeight));
    }

    /**
     * The picture a v1 setting of the profile ({@code GazePlay.properties}) points to, read only, used only when it
     * lies in the profile's data folder (links refused); empty otherwise.
     */
    public CompletableFuture<Optional<Image>> loadV1Image(String settingKey, double maxWidth, double maxHeight) {
        Objects.requireNonNull(settingKey, "settingKey");
        if (!GameStorage.V1_SETTING_PATTERN.matcher(settingKey).matches()) {
            throw new IllegalArgumentException("Invalid v1 setting (" + GameStorage.V1_SETTING_PATTERN + "): "
                + settingKey);
        }
        checkSize(maxWidth, maxHeight);
        return submit(() -> v1ImageFile(settingKey)
            .flatMap(found -> readImage(found.root(), found.file(), maxWidth, maxHeight)));
    }

    /**
     * The folder a v1 setting of the profile ({@code GazePlay.properties}) names (v1 WhereIsIt:
     * {@code WHERE_IS_IT_DIR}, a folder the caregiver chose anywhere on the computer, as {@code FILE_DIR}): empty when
     * the setting is missing, blank, not an absolute path, a network or device path ({@code \\host\share},
     * {@code //host/share}, {@code \\?\}, {@code \\.\}: never contacted) or the root of a volume. Only the
     * settings file is read: the folder itself is not looked at here, so that a slow disk never holds up this store's
     * thread (game data, high scores); check it on another thread with
     * {@link net.gazeplay.core.files.UserFolders#isFolder}. The folder may be a link, as v1 allows it; what is read
     * below it is confined by {@link net.gazeplay.core.files.UserFolders#at}. The path is never logged: it names the
     * user.
     *
     * @throws IllegalArgumentException for an invalid key ({@link GameStorage#V1_SETTING_PATTERN})
     */
    public CompletableFuture<Optional<Path>> loadV1Folder(String settingKey) {
        Objects.requireNonNull(settingKey, "settingKey");
        if (!GameStorage.V1_SETTING_PATTERN.matcher(settingKey).matches()) {
            throw new IllegalArgumentException("Invalid v1 setting (" + GameStorage.V1_SETTING_PATTERN + "): "
                + settingKey);
        }
        return submit(() -> v1Path(settingKey).filter(folder -> {
            if (folder.getNameCount() > 0) {
                return true;
            }
            log.info("v1 setting {} ignored: the root of a volume", settingKey);
            return false;
        }));
    }

    /**
     * The absolute path, normalized, a v1 setting of the profile holds; empty when the settings cannot be read, or
     * when the setting is missing, blank, invalid or relative (a v1 default: a resource of the 1.x, not a file of
     * the user).
     */
    private Optional<Path> v1Path(String settingKey) {
        Path settings = profile.resolve(SETTINGS_FILE);
        try {
            ConfinedPaths.requireNoLinkBelow(profile, settings);
            if (!Files.isRegularFile(settings, LinkOption.NOFOLLOW_LINKS)
                || Files.size(settings) > MAX_SETTINGS_BYTES) {
                return Optional.empty();
            }
        } catch (IOException e) {
            log.warn("Settings of the profile not read for {}: {}", settingKey, e.getClass().getSimpleName());
            return Optional.empty();
        }
        String value = LegacySettingsReader.load(settings).getProperty(settingKey);
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        if (isNetworkOrDevicePath(value.strip())) {
            log.info("v1 setting {} ignored: a network or device path", settingKey);
            return Optional.empty();
        }
        Path file;
        try {
            file = Path.of(value.strip());
        } catch (InvalidPathException e) {
            log.info("v1 setting {} ignored: not a path", settingKey);
            return Optional.empty();
        }
        return file.isAbsolute() ? Optional.of(file.normalize()) : Optional.empty();
    }

    /**
     * Whether {@code path} is a network (UNC) or device path: it starts with two separators, {@code \\host\share},
     * {@code //host/share} (v1 wrote Windows paths with {@code /}), {@code \\?\...}, {@code \\.\...}. Opening one
     * would contact another computer (and send the user's Windows credentials) or a device.
     */
    public static boolean isNetworkOrDevicePath(String path) {
        return path.length() >= 2 && isSeparator(path.charAt(0)) && isSeparator(path.charAt(1));
    }

    private static boolean isSeparator(char c) {
        return c == '\\' || c == '/';
    }

    /** A file of the profile's data folder and the folder it is confined to. */
    private record Confined(Path root, Path file) {
    }

    /**
     * The file named by the v1 setting {@code settingKey}, when it is an absolute path in the profile's data folder
     * (as seen from the profile folder, or from its real folder when the profile folder is a link). The path is never
     * logged: it names the user.
     */
    private Optional<Confined> v1ImageFile(String settingKey) {
        Optional<Path> path = v1Path(settingKey);
        if (path.isEmpty()) {
            return Optional.empty();
        }
        Path normalized = path.get();
        List<Path> roots = new ArrayList<>(List.of(profile));
        try {
            roots.add(profile.toRealPath());
        } catch (IOException e) {
            log.debug("Profile folder not resolved: {}", e.getClass().getSimpleName());
        }
        for (Path root : roots) {
            Path data = root.resolve(DATA_FOLDER);
            if (normalized.startsWith(data) && !normalized.equals(data)) {
                return Optional.of(new Confined(root, normalized));
            }
        }
        log.warn("v1 setting {} ignored: its picture is not in the profile's data folder", settingKey);
        return Optional.empty();
    }

    /** A picture of {@code root}, decoded to fit; empty (logged with its name) when it cannot be used. */
    private static Optional<Image> readImage(Path root, Path file, double maxWidth, double maxHeight) {
        String name = String.valueOf(file.getFileName());
        try {
            ConfinedPaths.requireNoLinkBelow(root, file);
            BasicFileAttributes attributes;
            try {
                attributes = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            } catch (NoSuchFileException e) {
                return Optional.empty();
            }
            String lower = name.toLowerCase(Locale.ROOT);
            if (!attributes.isRegularFile()
                || IMAGE_EXTENSIONS.stream().noneMatch(extension -> lower.endsWith("." + extension))) {
                log.warn("Picture {} ignored: not a regular PNG, JPEG, GIF or BMP file", name);
                return Optional.empty();
            }
            if (attributes.size() > GameStorage.MAX_IMAGE_BYTES) {
                log.warn("Picture {} ignored: {} bytes, more than {}", name, attributes.size(),
                    GameStorage.MAX_IMAGE_BYTES);
                return Optional.empty();
            }
            return Optional.ofNullable(UserImageLibrary.decodeFitting(file.toUri().toURL(), maxWidth, maxHeight));
        } catch (IOException | RuntimeException e) {
            log.warn("Picture {} not read: {}", name, e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private static void checkSize(double maxWidth, double maxHeight) {
        if (!(maxWidth > 0) || !(maxHeight > 0) || Double.isInfinite(maxWidth) || Double.isInfinite(maxHeight)) {
            throw new IllegalArgumentException("Invalid size " + maxWidth + " x " + maxHeight);
        }
    }

    /** {@code <profile>/data/<gameId>/<key>.txt}, after checking the names. */
    Path dataFile(String gameId, String key) {
        return dataFile(gameId, key, TEXT_SUFFIX);
    }

    /** {@code <profile>/data/<gameId>/<key><suffix>}, after checking the names. */
    Path dataFile(String gameId, String key, String suffix) {
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(key, "key");
        if (!GameDescriptor.ID_PATTERN.matcher(gameId).matches()) {
            throw new IllegalArgumentException("Invalid game id: " + gameId);
        }
        if (!GameStorage.KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid key (" + GameStorage.KEY_PATTERN + "): " + key);
        }
        return profile.resolve(DATA_FOLDER).resolve(gameId).resolve(key + suffix);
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
            log.warn("Game data {} not read: {}", file.getFileName(), e.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    /** Creates the folder of {@code file}, confined, and checks that {@code file} may be replaced. */
    private void prepareWrite(Path file) throws IOException {
        ConfinedPaths.requireNoLinkBelow(profile, file);
        Files.createDirectories(file.getParent());
        // Checked again once created: a link put there meanwhile is never written through.
        ConfinedPaths.requireNoLinkBelow(profile, file);
        if (Files.isSymbolicLink(file) || (Files.exists(file, LinkOption.NOFOLLOW_LINKS)
            && !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))) {
            throw new IOException("Not a regular file: " + file.getFileName());
        }
    }

    /** Writes {@code text} to a temporary file of the same folder, then moves it over {@code file}. */
    private void write(Path file, String text) throws IOException {
        Path folder = file.getParent();
        prepareWrite(file);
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
