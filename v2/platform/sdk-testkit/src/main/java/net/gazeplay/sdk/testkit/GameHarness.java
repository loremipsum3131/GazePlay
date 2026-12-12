package net.gazeplay.sdk.testkit;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import net.gazeplay.core.data.GameDataStore;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.core.session.GameSession;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.Settings;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * Runs a real game session in a window, drives the gaze, and checks on {@link #close()} that the game left
 * nothing behind: empty scope, no gaze registration, no node, and the game instance garbage-collectable.
 *
 * <pre>{@code
 * try (GameHarness h = GameHarness.launch(BubblesGame.class, BubblesVariant.TOP, fastSettings)) {
 *     h.fixate(h.find(node -> node.getStyleClass().contains("bubble")), Duration.ofMillis(500));
 *     assertThat(h.goalsReached()).isPositive();
 * }
 * }</pre>
 */
public final class GameHarness implements AutoCloseable {

    private final ScriptedGazeSource gaze = new ScriptedGazeSource();
    private Stage stage;
    private FxGazeService gazeService;
    private GameSession session;
    private GameDataStore gameData;
    private int fileDialogs;
    private final java.util.concurrent.atomic.AtomicInteger printDialogs = new java.util.concurrent.atomic.AtomicInteger();
    /** Width and height of each page printed. */
    private final List<int[]> printed = new java.util.concurrent.CopyOnWriteArrayList<>();
    private boolean ended;

    private GameHarness() {
    }

    /** Starts {@code game} with {@code variant} in an 1280x800 window. */
    public static <V extends Enum<V>> GameHarness launch(Class<? extends Game<V>> game, V variant, Settings settings) {
        return launch(game, variant, settings, Options.DEFAULT);
    }

    /**
     * What the application would give the game besides its settings: the number chosen on the variant screen, the
     * file the caregiver chooses in the file dialog, the profile folder of {@link GameContext#storage()},
     * {@code GAZE_DRIVEN_CURSOR}.
     *
     * @param variantNumber    number of a {@link net.gazeplay.sdk.NumberedVariant}, or null for its default
     * @param chosenFile       file every file dialog returns, or null: the dialog is cancelled (never the real dialog)
     * @param profileDirectory profile folder (a temporary folder of the test) where {@code storage()} writes
     *                         {@code data/<id>/<key>.txt}, or null: data kept in memory for the game only
     * @param gazeDrivenCursor clicks ignored by {@link net.gazeplay.sdk.Caregiver#onClick}, as with
     *                         {@code GAZE_DRIVEN_CURSOR}
     * @param filesDirectory   the user's files directory ({@code FILE_DIR}, a temporary folder of the test) read by
     *                         {@link GameContext#userFiles} and {@link GameContext#userImages}, or null: empty
     * @param variantFolder    the folder chosen with a {@link net.gazeplay.sdk.UserFolderVariant}, or null
     * @param printer          whether a printer exists (the scripted printer accepts every page; never a real one)
     * @param legacyVariantFolder the v1 folder chosen with a {@link net.gazeplay.sdk.UserFolderVariant} whose
     *                         {@code legacyFolderSetting()} names one (a temporary folder of the test), or null
     */
    public record Options(Integer variantNumber, java.nio.file.Path chosenFile, java.nio.file.Path profileDirectory,
                          boolean gazeDrivenCursor, java.nio.file.Path filesDirectory, String variantFolder,
                          boolean printer, java.nio.file.Path legacyVariantFolder) {

        /** Nothing chosen, data in memory, clicks accepted, a printer. */
        public static final Options DEFAULT = new Options(null, null, null, false, null, null, true, null);

        /** The options before the v1 folders of the variants. */
        public Options(Integer variantNumber, java.nio.file.Path chosenFile, java.nio.file.Path profileDirectory,
                       boolean gazeDrivenCursor, java.nio.file.Path filesDirectory, String variantFolder,
                       boolean printer) {
            this(variantNumber, chosenFile, profileDirectory, gazeDrivenCursor, filesDirectory, variantFolder, printer,
                null);
        }

        /** The options of the first SDK extensions. */
        public Options(Integer variantNumber, java.nio.file.Path chosenFile, java.nio.file.Path profileDirectory,
                       boolean gazeDrivenCursor) {
            this(variantNumber, chosenFile, profileDirectory, gazeDrivenCursor, null, null, true);
        }

        public Options withVariantNumber(int number) {
            return new Options(number, chosenFile, profileDirectory, gazeDrivenCursor, filesDirectory, variantFolder,
                printer, legacyVariantFolder);
        }

        public Options withChosenFile(java.nio.file.Path file) {
            return new Options(variantNumber, file, profileDirectory, gazeDrivenCursor, filesDirectory, variantFolder,
                printer, legacyVariantFolder);
        }

        public Options withProfileDirectory(java.nio.file.Path directory) {
            return new Options(variantNumber, chosenFile, directory, gazeDrivenCursor, filesDirectory, variantFolder,
                printer, legacyVariantFolder);
        }

        public Options withGazeDrivenCursor() {
            return new Options(variantNumber, chosenFile, profileDirectory, true, filesDirectory, variantFolder,
                printer, legacyVariantFolder);
        }

        public Options withFilesDirectory(java.nio.file.Path directory) {
            return new Options(variantNumber, chosenFile, profileDirectory, gazeDrivenCursor, directory, variantFolder,
                printer, legacyVariantFolder);
        }

        public Options withVariantFolder(String folder) {
            return new Options(variantNumber, chosenFile, profileDirectory, gazeDrivenCursor, filesDirectory, folder,
                printer, legacyVariantFolder);
        }

        /** The v1 folder chosen on the variant screen ({@code WHERE_IS_IT_DIR} of v1 WhereIsIt). */
        public Options withLegacyVariantFolder(java.nio.file.Path folder) {
            return new Options(variantNumber, chosenFile, profileDirectory, gazeDrivenCursor, filesDirectory,
                variantFolder, printer, folder);
        }

        /** No printer: {@link net.gazeplay.sdk.Caregiver#print} reports that nothing was printed. */
        public Options withoutPrinter() {
            return new Options(variantNumber, chosenFile, profileDirectory, gazeDrivenCursor, filesDirectory,
                variantFolder, false, legacyVariantFolder);
        }
    }

    /** Starts {@code game} with {@code variant} and {@code options} in an 1280x800 window. */
    public static <V extends Enum<V>> GameHarness launch(Class<? extends Game<V>> game, V variant, Settings settings,
                                                         Options options) {
        GameHarness harness = new GameHarness();
        java.util.Objects.requireNonNull(options, "options");
        GameDescriptor descriptor = GameDescriptor.of(game);
        FxToolkit.run(() -> {
            Pane root = new Pane();
            harness.stage = new Stage();
            Scene scene = new Scene(root, 1280, 800);
            harness.stage.setScene(scene);
            harness.stage.show();
            parkPointer(harness.stage);
            harness.gazeService = new FxGazeService(Optional.of(harness.gaze));
            harness.gazeService.start();
            harness.session = new GameSession(descriptor, variant, settings, options.filesDirectory(),
                harness.gazeService, root, () -> harness.ended = true, 42L);
            if (options.variantFolder() != null) {
                harness.session.setVariantFolder(options.variantFolder());
            }
            if (options.legacyVariantFolder() != null) {
                harness.session.setLegacyVariantFolder(options.legacyVariantFolder());
            }
            boolean printer = options.printer();
            harness.session.setPrinting(() -> {
                if (!printer) {
                    return Optional.empty();
                }
                return Optional.of(new net.gazeplay.core.session.Printing.Job() {
                    @Override
                    public boolean showDialog(javafx.stage.Window owner) {
                        harness.printDialogs.incrementAndGet();
                        return true;
                    }

                    @Override
                    public boolean print(javafx.scene.image.Image image) {
                        harness.printed.add(new int[] {(int) image.getWidth(), (int) image.getHeight()});
                        return true;
                    }

                    @Override
                    public void cancel() {
                        // nothing to give up
                    }
                });
            });
            if (options.variantNumber() != null) {
                harness.session.setVariantNumber(options.variantNumber());
            }
            java.nio.file.Path chosen = options.chosenFile();
            harness.session.setFileChoice((owner, title, filterName, extensions) -> {
                harness.fileDialogs++;
                return Optional.ofNullable(chosen);
            });
            if (options.profileDirectory() != null) {
                harness.gameData = new GameDataStore(options.profileDirectory());
                harness.session.storeGameDataIn(harness.gameData);
            }
            harness.session.setClicksIgnored(options.gazeDrivenCursor());
            root.applyCss();
            root.layout();
        });
        try {
            FxToolkit.run(harness.session::start);
        } catch (RuntimeException | AssertionError e) {
            FxToolkit.run(() -> {
                harness.session.close();
                harness.gazeService.close();
                harness.stage.close();
            });
            if (harness.gameData != null) {
                harness.gameData.close();
            }
            throw e;
        }
        return harness;
    }

    /**
     * The real pointer is a gaze channel too (mouse mode): left over the game window, it would select targets
     * by itself. When it is over the window, it is moved to the screen corner farthest from the window; a
     * pointer elsewhere is left alone (on a developer's display, it moves only if it was over the test window).
     */
    private static void parkPointer(Stage stage) {
        javafx.scene.robot.Robot robot = new javafx.scene.robot.Robot();
        javafx.geometry.Point2D pointer = robot.getMousePosition();
        boolean overWindow = pointer.getX() >= stage.getX() && pointer.getX() < stage.getX() + stage.getWidth()
            && pointer.getY() >= stage.getY() && pointer.getY() < stage.getY() + stage.getHeight();
        if (!overWindow) {
            return;
        }
        javafx.geometry.Rectangle2D screen = javafx.stage.Screen.getPrimary().getBounds();
        double spaceLeft = stage.getX() - screen.getMinX();
        double spaceRight = screen.getMaxX() - stage.getX() - stage.getWidth();
        double spaceTop = stage.getY() - screen.getMinY();
        double spaceBottom = screen.getMaxY() - stage.getY() - stage.getHeight();
        robot.mouseMove(spaceLeft > spaceRight ? screen.getMinX() : screen.getMaxX() - 1,
            spaceTop > spaceBottom ? screen.getMinY() : screen.getMaxY() - 1);
    }

    /**
     * Waits until {@code condition} holds, at most {@code timeout}: for
     * assertions that depend on animations, never a fixed duration (machines under load are slow). The
     * condition is evaluated on the calling thread: read the scene through {@link FxToolkit#call}.
     *
     * @throws AssertionError if the condition still does not hold after {@code timeout}
     */
    public void waitUntil(java.util.function.BooleanSupplier condition, Duration timeout, String what) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Timed out after " + timeout.toMillis() + " ms waiting for " + what);
            }
            waitFor(Duration.ofMillis(20));
        }
    }

    /** Gaze targets and recordings registered right now ({@code FxGazeService.registeredCount()}). */
    public int gazeRegistrations() {
        return FxToolkit.call(gazeService::registeredCount);
    }

    /** The context given to the game. */
    public GameContext context() {
        return session;
    }

    /** First node of the game matching {@code filter} (depth-first). */
    public Node find(Predicate<Node> filter) {
        return FxToolkit.call(() -> findIn(session.root(), filter)
            .orElseThrow(() -> new AssertionError("No node matches in the game")));
    }

    private static Optional<Node> findIn(Node node, Predicate<Node> filter) {
        if (filter.test(node)) {
            return Optional.of(node);
        }
        if (node instanceof javafx.scene.Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Optional<Node> found = findIn(child, filter);
                if (found.isPresent()) {
                    return found;
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Looks at the first node matching {@code filter} (followed if it moves) for {@code duration}, without
     * handing the node to the test (so that the leak check of {@link #close()} stays reliable).
     */
    public void fixate(Predicate<Node> filter, Duration duration) {
        fixate(find(filter), duration);
    }

    /** Looks at the centre of {@code node} (followed if it moves) for {@code duration}, in real time. */
    public void fixate(Node node, Duration duration) {
        fixate(node, 0, 0, duration);
    }

    /**
     * Looks at a point offset from the centre of {@code node} for {@code duration}, like an imprecise eye
     * tracker. The offset is a fraction of the node's half width / half height, measured on the node's bounds
     * when the fixation starts (the point does not follow later size changes, only moves).
     */
    public void fixate(Predicate<Node> filter, double offsetX, double offsetY, Duration duration) {
        fixate(find(filter), offsetX, offsetY, duration);
    }

    /**
     * Looks at the point ({@code x}, {@code y}) of the first node matching {@code filter}, in that node's own
     * coordinates, without following the node: a gaze resting on a place of the screen.
     */
    public void fixatePoint(Predicate<Node> filter, double x, double y, Duration duration) {
        Node node = find(filter);
        javafx.geometry.Point2D point = FxToolkit.call(() -> node.localToScreen(x, y));
        long end = System.nanoTime() + duration.toNanos();
        while (System.nanoTime() < end) {
            gaze.lookAt(point.getX(), point.getY());
            sleep(10);
        }
        sleep(50);
    }

    private void fixate(Node node, double offsetX, double offsetY, Duration duration) {
        double[] half = FxToolkit.call(() -> {
            Bounds bounds = node.getBoundsInParent();
            return new double[] {bounds.getWidth() / 2, bounds.getHeight() / 2};
        });
        double[] start = FxToolkit.call(() -> new double[] {node.getLayoutX(), node.getLayoutY()});
        double[] firstCentre = FxToolkit.call(() -> {
            Bounds bounds = node.localToScreen(node.getBoundsInLocal());
            return new double[] {bounds.getCenterX(), bounds.getCenterY()};
        });
        long end = System.nanoTime() + duration.toNanos();
        while (System.nanoTime() < end) {
            double[] centre = FxToolkit.call(() -> {
                // Follows moves (layout) but not growth: the aimed point stays where the eye is.
                double dx = node.getLayoutX() - start[0];
                double dy = node.getLayoutY() - start[1];
                return new double[] {firstCentre[0] + dx + offsetX * half[0], firstCentre[1] + dy + offsetY * half[1]};
            });
            if (centre != null) {
                gaze.lookAt(centre[0], centre[1]);
            }
            sleep(10);
        }
        sleep(50); // let the last frame process the samples
    }

    /** Looks at an empty corner of the screen. */
    public void lookAway() {
        gaze.lookAt(-10_000, -10_000);
        sleep(50);
    }

    /** Lets the game run for {@code duration} without new gaze input. */
    public void waitFor(Duration duration) {
        sleep(duration.toMillis());
    }

    /** Goals reached so far. */
    public int goalsReached() {
        return FxToolkit.call(() -> session.stats().goalsReachedProperty().get());
    }

    /** Whether the game asked to end. */
    public boolean ended() {
        return FxToolkit.call(() -> ended);
    }

    /**
     * Ends the session and checks that the game left nothing behind: the session (game context), every node
     * of the game and the game instance must become garbage-collectable while the window and the gaze
     * service stay alive, as in the application where they outlive every game. A test must not keep
     * references to game nodes when the harness closes (use the {@link #fixate(Predicate, Duration)} form).
     */
    @Override
    public void close() {
        List<WeakReference<Object>> watched = new ArrayList<>();
        try {
            FxToolkit.run(() -> {
                watched.add(new WeakReference<>(session));
                watched.add(new WeakReference<>(session.gameReference().get()));
                collectNodes(session.root(), watched);
                session.close();
            });
            session = null;
            // JavaFX may hold a transient reference until its next pulse (last mouse target, stopped animation
            // still listed by the timer): let it run between collections, for up to 3 s under load.
            for (int i = 0; i < 100 && watched.stream().anyMatch(ref -> ref.get() != null); i++) {
                FxToolkit.run(() -> { });
                System.gc();
                sleep(30);
            }
            List<String> leaked = watched.stream().map(WeakReference::get).filter(java.util.Objects::nonNull)
                .map(object -> object.getClass().getName() + describe(object)).toList();
            if (!leaked.isEmpty()) {
                throw new AssertionError(leaked.size() + " object(s) of the game are still reachable after it ended: "
                    + leaked + ": memory leak. Typical causes: an animation, timer or listener not registered in "
                    + "context.scope(), or a listener on the scene or the stage.");
            }
            if (FxToolkit.call(gazeService::registeredCount) != 0) {
                throw new AssertionError("Gaze targets still registered after the game ended");
            }
        } finally {
            FxToolkit.run(() -> {
                gazeService.close();
                stage.close();
            });
            gazeService = null;
            stage = null;
            if (gameData != null) {
                // Waits for the data the game saved: the test can read the files afterwards.
                gameData.close();
                gameData = null;
            }
        }
    }

    /**
     * The pointer channel ({@link net.gazeplay.sdk.GazeChannel#POINTER}) on the first node matching {@code filter}:
     * a pointer event of {@code type} at ({@code x}, {@code y}) in the node's coordinates, delivered to the node as
     * JavaFX would deliver it (without moving the real pointer).
     */
    public void pointer(Predicate<Node> filter, net.gazeplay.gaze.GazeEventType type, double x, double y) {
        Node node = find(filter);
        javafx.event.EventType<javafx.scene.input.MouseEvent> eventType = switch (type) {
            case ENTERED -> javafx.scene.input.MouseEvent.MOUSE_ENTERED;
            case MOVED -> javafx.scene.input.MouseEvent.MOUSE_MOVED;
            case EXITED -> javafx.scene.input.MouseEvent.MOUSE_EXITED;
        };
        FxToolkit.run(() -> javafx.event.Event.fireEvent(node, mouseEvent(node, eventType, x, y)));
    }

    /**
     * A click of the primary button of the pointer at the centre of the first node matching {@code filter} (press and
     * release without moving), delivered to the node as JavaFX would deliver it.
     */
    public void click(Predicate<Node> filter) {
        Node node = find(filter);
        FxToolkit.run(() -> {
            Bounds bounds = node.getBoundsInLocal();
            javafx.event.Event.fireEvent(node, mouseEvent(node, javafx.scene.input.MouseEvent.MOUSE_CLICKED,
                bounds.getCenterX(), bounds.getCenterY()));
        });
    }

    private static javafx.scene.input.MouseEvent mouseEvent(Node node,
                                                            javafx.event.EventType<javafx.scene.input.MouseEvent> type,
                                                            double x, double y) {
        javafx.geometry.Point2D screen = node.localToScreen(x, y);
        boolean click = type == javafx.scene.input.MouseEvent.MOUSE_CLICKED;
        return new javafx.scene.input.MouseEvent(type, x, y, screen.getX(), screen.getY(),
            click ? javafx.scene.input.MouseButton.PRIMARY : javafx.scene.input.MouseButton.NONE, click ? 1 : 0,
            false, false, false, false, false, false, false, false, false, true, null);
    }

    /** How many print dialogs the game opened ({@link net.gazeplay.sdk.Caregiver#print}). */
    public int printDialogs() {
        return printDialogs.get();
    }

    /** Width and height (pixels) of each picture printed, in order. */
    public List<int[]> printedPages() {
        return List.copyOf(printed);
    }

    /** The reports the game wrote ({@link GameContext#report()}), as CSV texts, kept in memory by the harness. */
    public List<String> reports() {
        return FxToolkit.call(session::reports);
    }

    /** How many file dialogs the game opened ({@link net.gazeplay.sdk.Caregiver#chooseImage}, {@code chooseFile}). */
    public int fileDialogs() {
        return FxToolkit.call(() -> fileDialogs);
    }

    private static String describe(Object object) {
        return object instanceof Node node && !node.getStyleClass().isEmpty() ? node.getStyleClass().toString() : "";
    }

    private static void collectNodes(Node node, List<WeakReference<Object>> watched) {
        if (node instanceof javafx.scene.Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                watched.add(new WeakReference<>(child));
                collectNodes(child, watched);
            }
        }
    }

    private static void sleep(long millis) {
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
