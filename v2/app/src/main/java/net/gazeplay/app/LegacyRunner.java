package net.gazeplay.app;

import javafx.application.Platform;
import net.gazeplay.core.gaze.FxGazeService;
import net.gazeplay.legacy.LegacyGame;
import net.gazeplay.legacy.LegacyLaunch;
import net.gazeplay.legacy.LegacyProcessTree;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Runs the GazePlay 1.x games with the 1.x distribution (ADR-0010), one at a time: checks the distribution and
 * starts the game off the JavaFX thread, follows its processes, and lets the eye tracker go while it runs (in
 * v1 only the game's process read it).
 * <p>
 * A start can be cancelled while the distribution is being checked (a few seconds): the game's process, if it
 * starts anyway, is stopped at once, so that it never covers what the player chose meanwhile. Every method is
 * called on the JavaFX thread; {@link Screens} is called back on it.
 */
final class LegacyRunner implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(LegacyRunner.class);

    /** What the application shows around a 1.x game. JavaFX thread. */
    interface Screens {
        /** The game is starting: a screen without gaze targets. */
        void starting(String name);

        /** The game runs in its own window: a screen without gaze targets, with a way to stop it. */
        void running(String name);

        /** The game ended, or could not start ({@code failed}): back to the menu. */
        void ended(String name, boolean failed);
    }

    /** Starts the process of a 1.x game (blocking: checks the distribution). Replaced in tests. */
    @FunctionalInterface
    interface Starter {
        Process start(LegacyGames games, LegacyGame game, String variant) throws IOException;
    }

    /** One start asked for; cancelled when the player leaves before the game has started. */
    private static final class Attempt {
        final String name;
        volatile boolean cancelled;

        Attempt(String name) {
            this.name = name;
        }
    }

    private final LegacyGames games;
    private final FxGazeService gaze;
    private final Screens screens;
    private final Starter starter;
    /** Checks the 1.x distribution and starts its games, off the JavaFX thread (released by {@link #close}). */
    private final ExecutorService starterThread = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "gazeplay-legacy-start");
        thread.setDaemon(true);
        return thread;
    });
    private Attempt starting;
    private LegacyProcessTree running;
    /** Set on the JavaFX thread by {@link #close}, read by {@link #starterThread}. */
    private volatile boolean closed;

    LegacyRunner(LegacyGames games, FxGazeService gaze, Screens screens, Starter starter) {
        this.games = games;
        this.gaze = gaze;
        this.screens = screens;
        this.starter = starter;
        // First check of the 1.x distribution while the menu is shown (a few seconds): the launch of a 1.x game
        // then reads again only the files that changed since.
        starterThread.execute(() -> games.installation().verify());
    }

    /** The real start: the 1.x command, full screen, in the distribution, once it is verified. */
    static Process launch(LegacyGames games, LegacyGame game, String variant) throws IOException {
        Path userHome = Path.of(System.getProperty("user.home"));
        // Full screen (no --width/--height): the 1.x variant dialog is cut in a reduced window.
        List<String> command = LegacyLaunch.command(games.installation(), game, variant, games.user(), userHome, 0, 0);
        return LegacyLaunch.start(games.installation(), command, userHome);
    }

    /** Whether a game is being started (distribution being checked). */
    boolean isStarting() {
        return starting != null;
    }

    /** Whether a game runs. */
    boolean isRunning() {
        return running != null;
    }

    /**
     * Starts {@code game}, unless one is already starting or running.
     *
     * @param variant v1 variant (already checked), or null: the 1.x game asks for it
     */
    void start(LegacyGame game, String variant, String name) {
        if (starting != null || running != null || closed) {
            return;
        }
        Attempt attempt = new Attempt(name);
        starting = attempt;
        screens.starting(name);
        starterThread.execute(() -> {
            if (closed || attempt.cancelled) {
                return;
            }
            Process process = null;
            Exception failure = null;
            try {
                process = starter.start(games, game, variant);
            } catch (IOException | RuntimeException e) {
                failure = e;
            }
            if (process != null && (closed || attempt.cancelled)) {
                // Left meanwhile, or application exit (the JavaFX thread may already be gone).
                destroy(process);
                return;
            }
            Process started = process;
            Exception error = failure;
            Platform.runLater(() -> started(attempt, game, started, error));
        });
    }

    private void started(Attempt attempt, LegacyGame game, Process process, Exception failure) {
        if (closed || attempt.cancelled || attempt != starting) {
            if (process != null) {
                log.info("GazePlay 1.x game {} started after it was cancelled: stopped", game.nameCode());
                destroy(process);
            }
            return;
        }
        starting = null;
        if (process == null) {
            log.error("Cannot start the GazePlay 1.x game {}", game.nameCode(), failure);
            screens.ended(attempt.name, true);
            return;
        }
        log.info("GazePlay 1.x game {} started (pid {})", game.nameCode(), process.pid());
        // The 1.x variant dialog starts the game in another process: the whole tree is followed.
        LegacyProcessTree[] tree = new LegacyProcessTree[1];
        tree[0] = new LegacyProcessTree(process, games.installation().java(),
            code -> Platform.runLater(() -> ended(tree[0], game, attempt.name, code)));
        running = tree[0];
        // In v1 only the game's process read the eye tracker: GazePlay 2 lets it go until the game ends.
        gaze.setTrackerSuspended(true);
        screens.running(attempt.name);
    }

    private void ended(LegacyProcessTree tree, LegacyGame game, String name, int code) {
        if (tree != running) {
            return;
        }
        boolean stoppedHere = tree.destroyRequested();
        tree.close();
        running = null;
        gaze.setTrackerSuspended(false);
        log.info("GazePlay 1.x game {} ended with code {}", game.nameCode(), code);
        // Exit code of the first 1.x process (the variant dialog when the game asked for a variant).
        screens.ended(name, code != 0 && !stoppedHere);
    }

    /** Cancels the start in progress, if any: its process will be stopped as soon as it exists. */
    void cancelStart() {
        if (starting != null) {
            log.info("Start of the GazePlay 1.x game {} cancelled", starting.name);
            starting.cancelled = true;
            starting = null;
        }
    }

    /** Ends the running game, if any ({@link Screens#ended} is called when its processes have ended). */
    void stop() {
        if (running != null) {
            log.info("Stopping the GazePlay 1.x game");
            running.destroy();
        }
    }

    private static void destroy(Process process) {
        process.descendants().forEach(ProcessHandle::destroy);
        process.destroy();
    }

    /** Application exit: cancels a start, ends the running game and releases the starting thread. */
    @Override
    public void close() {
        closed = true;
        cancelStart();
        stop();
        starterThread.shutdownNow();
    }
}
