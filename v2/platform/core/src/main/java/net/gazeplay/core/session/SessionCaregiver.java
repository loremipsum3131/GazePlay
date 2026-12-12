package net.gazeplay.core.session;

import javafx.application.Platform;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Window;
import net.gazeplay.core.media.UserImageLibrary;
import net.gazeplay.sdk.Caregiver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/**
 * {@link Caregiver} of a game session: clicks of the pointer and file dialogs. Files are read and pictures decoded
 * on one background thread, stopped when the session ends; results come back on the JavaFX thread only while the
 * session is open.
 */
final class SessionCaregiver implements Caregiver {

    private static final Logger log = LoggerFactory.getLogger(SessionCaregiver.class);
    /** Clicks this soon after the game started are ignored (second click of a double click on the variant tile). */
    static final long START_GUARD_NANOS = 400_000_000L;
    /** Extensions of the pictures JavaFX decodes. */
    static final List<String> IMAGE_EXTENSIONS = List.of("png", "jpg", "jpeg", "gif", "bmp");

    private final DefaultGameScope scope;
    private final Node root;
    private final java.util.function.BooleanSupplier open;
    private FileChoice fileChoice = FileChoice.SYSTEM;
    private boolean clicksIgnored;
    private long startNanos = Long.MIN_VALUE;
    /** True while an {@link #onClick} action runs: file dialogs open only then. */
    private boolean inClick;
    private ExecutorService reader;

    SessionCaregiver(DefaultGameScope scope, Node root, java.util.function.BooleanSupplier open) {
        this.scope = scope;
        this.root = root;
        this.open = open;
    }

    void setFileChoice(FileChoice fileChoice) {
        this.fileChoice = Objects.requireNonNull(fileChoice, "fileChoice");
    }

    /** {@code GAZE_DRIVEN_CURSOR}: the clicks are those of the program that drives the pointer from the eyes. */
    void setClicksIgnored(boolean ignored) {
        this.clicksIgnored = ignored;
    }

    /** When the game started ({@link System#nanoTime()}): clicks of the next {@link #START_GUARD_NANOS} are ignored. */
    void started(long nanos) {
        this.startNanos = nanos;
    }

    @Override
    public ClickRegistration onClick(Node node, Runnable action) {
        Objects.requireNonNull(node, "node");
        Objects.requireNonNull(action, "action");
        scope.ensureOpen();
        EventHandler<MouseEvent> clicked = event -> {
            if (event.getButton() != MouseButton.PRIMARY || !event.isStillSincePress() || clicksIgnored
                || (startNanos != Long.MIN_VALUE && System.nanoTime() - startNanos < START_GUARD_NANOS)) {
                return;
            }
            inClick = true;
            try {
                action.run();
            } catch (RuntimeException e) {
                log.error("Error in a click action of the game", e);
            } finally {
                inClick = false;
            }
        };
        node.addEventHandler(MouseEvent.MOUSE_CLICKED, clicked);
        Runnable[] release = new Runnable[1];
        release[0] = () -> {
            scope.remove(release[0]);
            node.removeEventHandler(MouseEvent.MOUSE_CLICKED, clicked);
        };
        scope.add(release[0]);
        return release[0]::run;
    }

    @Override
    public void chooseImage(String title, double maxWidth, double maxHeight, Consumer<Image> onChosen) {
        Objects.requireNonNull(onChosen, "onChosen");
        if (!(maxWidth > 0) || !(maxHeight > 0)) {
            throw new IllegalArgumentException("Invalid size " + maxWidth + " x " + maxHeight);
        }
        choose(title, "Images", IMAGE_EXTENSIONS).ifPresent(file -> inBackground(() -> {
            try {
                return UserImageLibrary.decodeFitting(file.toUri().toURL(), maxWidth, maxHeight);
            } catch (MalformedURLException e) {
                return null;
            }
        }, onChosen));
    }

    @Override
    public void chooseFile(String title, String filterName, List<String> extensions, Consumer<byte[]> onChosen) {
        Objects.requireNonNull(filterName, "filterName");
        Objects.requireNonNull(onChosen, "onChosen");
        if (extensions.isEmpty()
            || !extensions.stream().allMatch(extension -> EXTENSION_PATTERN.matcher(extension).matches())) {
            throw new IllegalArgumentException("Invalid extensions (" + EXTENSION_PATTERN + "): " + extensions);
        }
        choose(title, filterName, List.copyOf(extensions)).ifPresent(file -> inBackground(() -> read(file), onChosen));
    }

    private Optional<Path> choose(String title, String filterName, List<String> extensions) {
        Objects.requireNonNull(title, "title");
        scope.ensureOpen();
        if (!inClick) {
            throw new IllegalStateException("A file dialog opens only from a Caregiver.onClick action: "
                + "a dialog opened by gaze could not be closed by gaze");
        }
        Window owner = root.getScene() == null ? null : root.getScene().getWindow();
        Optional<Path> chosen = fileChoice.choose(owner, title, filterName, extensions);
        // The game may have ended while the dialog was open (quit key, end of the time).
        return open.getAsBoolean() ? chosen : Optional.empty();
    }

    /** The bytes of {@code file}; null when it cannot be read or is too large (logged with its name only). */
    private static byte[] read(Path file) {
        String name = String.valueOf(file.getFileName());
        try {
            if (!Files.isRegularFile(file)) {
                log.warn("Chosen file {} ignored: not a regular file", name);
                return null;
            }
            try (InputStream in = Files.newInputStream(file)) {
                byte[] bytes = in.readNBytes((int) MAX_FILE_BYTES + 1);
                if (bytes.length > MAX_FILE_BYTES) {
                    log.warn("Chosen file {} ignored: larger than {} bytes", name, MAX_FILE_BYTES);
                    return null;
                }
                return bytes;
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Chosen file {} not read: {}", name, e.getMessage());
            return null;
        }
    }

    /** Runs {@code work} in the background, then hands a non-null result to {@code then} if the game is still on. */
    private <T> void inBackground(java.util.function.Supplier<T> work, Consumer<T> then) {
        if (reader == null) {
            reader = Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "gazeplay-caregiver-files");
                thread.setDaemon(true);
                return thread;
            });
        }
        try {
            reader.execute(() -> {
                T result = work.get();
                if (result != null) {
                    Platform.runLater(() -> {
                        if (open.getAsBoolean()) {
                            try {
                                then.accept(result);
                            } catch (RuntimeException e) {
                                log.error("Error in the game while receiving a chosen file", e);
                            }
                        }
                    });
                }
            });
        } catch (RejectedExecutionException e) {
            log.debug("Chosen file ignored: the game has ended");
        }
    }

    /** Stops the background reads; their results are dropped. */
    void close() {
        if (reader != null) {
            reader.shutdownNow();
        }
    }
}
