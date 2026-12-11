package net.gazeplay.sdk.testkit;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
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
    private boolean ended;

    private GameHarness() {
    }

    /** Starts {@code game} with {@code variant} in an 1280x800 window. */
    public static <V extends Enum<V>> GameHarness launch(Class<? extends Game<V>> game, V variant, Settings settings) {
        GameHarness harness = new GameHarness();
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
            harness.session = new GameSession(descriptor, variant, settings, harness.gazeService, root,
                () -> harness.ended = true, 42L);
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
        }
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
