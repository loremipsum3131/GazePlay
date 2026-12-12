package net.gazeplay.core.session;

import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.media.AudioClip;
import net.gazeplay.core.files.UserFolders;
import net.gazeplay.core.media.UserImageLibrary;
import net.gazeplay.sdk.UserFiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.MalformedURLException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * {@link UserFiles} of a game session: reads, decodes and loads on one background thread of the session (stopped
 * when it ends), results on the JavaFX thread while the session is open. Without a files directory (tests without
 * one), every folder is empty.
 */
final class SessionUserFiles implements UserFiles {

    private static final Logger log = LoggerFactory.getLogger(SessionUserFiles.class);

    /** The folder, found at the first read (in the background); null: every folder is empty. */
    private final Supplier<UserFolders> folderLookup;
    private UserFolders folder;
    private boolean folderFound;
    private final double volume;
    private final BooleanSupplier open;
    private final Supplier<ExecutorService> worker;
    /** Sounds handed to the game, stopped when the session ends. JavaFX thread. */
    private final List<AudioClip> sounds;

    SessionUserFiles(UserFolders folder, double volume, BooleanSupplier open, Supplier<ExecutorService> worker,
                     List<AudioClip> sounds) {
        this(() -> folder, volume, open, worker, sounds);
    }

    /**
     * Files of a folder found at the first read, on the background thread (it may need I/O: a v1 setting read in
     * the profile); {@code folderLookup} returns null when there is none.
     */
    SessionUserFiles(Supplier<UserFolders> folderLookup, double volume, BooleanSupplier open,
                     Supplier<ExecutorService> worker, List<AudioClip> sounds) {
        this.folderLookup = Objects.requireNonNull(folderLookup, "folderLookup");
        this.volume = volume;
        this.open = open;
        this.worker = worker;
        this.sounds = sounds;
    }

    /** A single-thread executor for the reads of the user's files (daemon: reads only). */
    static ExecutorService newWorker() {
        return Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "gazeplay-user-files");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public void list(String path, Consumer<List<String>> then) {
        Objects.requireNonNull(then, "then");
        check(path);
        inBackground(() -> folder() == null ? List.of() : folder().list(path, false, MAX_ENTRIES), then);
    }

    @Override
    public void readText(String path, Consumer<Optional<String>> then) {
        Objects.requireNonNull(then, "then");
        check(path);
        inBackground(() -> Optional.ofNullable(folder() == null ? null : folder().read(path, MAX_TEXT_BYTES))
            .flatMap(bytes -> decode(bytes, path)), then);
    }

    @Override
    public void image(String path, double maxWidth, double maxHeight, Consumer<Optional<Image>> then) {
        Objects.requireNonNull(then, "then");
        check(path);
        UserFolders.requireExtension(path, IMAGE_EXTENSIONS);
        if (!(maxWidth > 0) || !(maxHeight > 0) || Double.isInfinite(maxWidth) || Double.isInfinite(maxHeight)) {
            throw new IllegalArgumentException("Invalid size " + maxWidth + " x " + maxHeight);
        }
        inBackground(() -> {
            Path file = folder() == null ? null : folder().regularFile(path, MAX_MEDIA_BYTES);
            if (file == null) {
                return Optional.empty();
            }
            try {
                return Optional.ofNullable(UserImageLibrary.decodeFitting(file.toUri().toURL(), maxWidth, maxHeight));
            } catch (MalformedURLException e) {
                return Optional.empty();
            }
        }, then);
    }

    @Override
    public void sound(String path, Consumer<Optional<UserSound>> then) {
        Objects.requireNonNull(then, "then");
        check(path);
        UserFolders.requireExtension(path, SOUND_EXTENSIONS);
        inBackground(() -> {
            Path file = folder() == null ? null : folder().regularFile(path, MAX_MEDIA_BYTES);
            if (file == null) {
                return Optional.<AudioClip>empty();
            }
            try {
                // Loads and decodes the whole sound: in the background, never on the JavaFX thread.
                return Optional.of(new AudioClip(file.toUri().toString()));
            } catch (RuntimeException e) {
                // Unsupported format, no codec (Linux without libav): the game goes on without this sound.
                log.warn("User sound {} not loaded: {}", file.getFileName(), e.getMessage());
                return Optional.<AudioClip>empty();
            }
        }, clip -> then.accept(clip.map(this::handOver)));
    }

    /** The folder, looked up once; background thread only (the single worker of the session). */
    private UserFolders folder() {
        if (!folderFound) {
            folder = folderLookup.get();
            folderFound = true;
        }
        return folder;
    }

    /** Registers {@code clip} for the end of the session (JavaFX thread) and wraps it for the game. */
    private UserSound handOver(AudioClip clip) {
        sounds.add(clip);
        return new UserSound() {
            @Override
            public void play() {
                if (open.getAsBoolean() && volume > 0) {
                    clip.stop();
                    clip.play(volume);
                }
            }

            @Override
            public void stop() {
                clip.stop();
            }
        };
    }

    private static Optional<String> decode(byte[] bytes, String path) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
            // A byte-order mark written by some editors (Windows Notepad) is not part of the text.
            return Optional.of(text.startsWith("\uFEFF") ? text.substring(1) : text);
        } catch (CharacterCodingException e) {
            log.warn("User file {} ignored: not UTF-8 text", lastName(path));
            return Optional.empty();
        }
    }

    private static String lastName(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /** Validates {@code path} at once (the game's mistake), before any I/O. */
    private static void check(String path) {
        // Same rules with or without a files directory: a test without one catches invalid paths too.
        UserFolders.checkPath(path);
    }

    /** Runs {@code work} in the background; its result goes to {@code then} on the JavaFX thread if the game is on. */
    private <T> void inBackground(Supplier<T> work, Consumer<T> then) {
        try {
            worker.get().execute(() -> {
                T result;
                try {
                    result = work.get();
                } catch (RuntimeException e) {
                    log.warn("User file not read: {}", e.getMessage());
                    return;
                }
                Platform.runLater(() -> {
                    if (open.getAsBoolean()) {
                        try {
                            then.accept(result);
                        } catch (RuntimeException e) {
                            log.error("Error in the game while receiving a user file", e);
                        }
                    }
                });
            });
        } catch (RejectedExecutionException e) {
            log.debug("User file ignored: the game has ended");
        }
    }

    /** Stops the sounds handed to the game (JavaFX thread). */
    static void stopAll(List<AudioClip> sounds) {
        new ArrayList<>(sounds).forEach(AudioClip::stop);
        sounds.clear();
    }
}
