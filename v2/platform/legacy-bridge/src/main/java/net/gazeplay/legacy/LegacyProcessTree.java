package net.gazeplay.legacy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

/**
 * A GazePlay 1.x process and every process it starts. A 1.x game started without a variant shows the 1.x
 * variant dialog, which starts the game in a new process and then ends: the game is over only when the
 * whole tree has ended. Descendants are recorded while their parent is alive (polled every
 * {@value #POLL_MILLIS} ms; 1.x waits seconds before its launcher ends), so they are still followed once
 * re-parented.
 */
public final class LegacyProcessTree implements AutoCloseable {

    static final long POLL_MILLIS = 200;
    private static final Logger log = LoggerFactory.getLogger(LegacyProcessTree.class);

    private final Process root;
    private final Set<ProcessHandle> known = new LinkedHashSet<>();
    private final CompletableFuture<Integer> ended = new CompletableFuture<>();
    private final ScheduledExecutorService poller;
    private final ScheduledFuture<?> polling;
    private final IntConsumer onEnded;
    private final String javaExecutable;
    private ScheduledFuture<?> forcedStop;
    private volatile boolean destroyRequested;

    /** Starts following {@code root} and its descendants. */
    public LegacyProcessTree(Process root) {
        this(root, null, code -> { });
    }

    /**
     * Starts following {@code root} and its descendants; {@code onEnded} receives the exit code of the first
     * process (-1 if the processes could not be followed) on a background thread, once.
     */
    public LegacyProcessTree(Process root, Path java, IntConsumer onEnded) {
        this.root = root;
        this.javaExecutable = java == null ? null : realPath(java);
        this.onEnded = onEnded;
        poller = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "gazeplay-legacy-watch");
            thread.setDaemon(true);
            return thread;
        });
        polling = poller.scheduleWithFixedDelay(this::poll, 0, POLL_MILLIS, TimeUnit.MILLISECONDS);
    }

    /** Completes with the exit code of the first process once every process of the tree has ended. */
    public CompletableFuture<Integer> ended() {
        return ended;
    }

    private void poll() {
        try {
            Set<ProcessHandle> snapshot;
            synchronized (known) {
                known.add(root.toHandle());
                for (ProcessHandle handle : Set.copyOf(known)) {
                    if (handle.isAlive()) {
                        handle.descendants().filter(this::isGameProcess).forEach(known::add);
                    }
                }
                known.removeIf(handle -> !handle.isAlive() && !handle.equals(root.toHandle()));
                snapshot = Set.copyOf(known);
            }
            if (snapshot.stream().noneMatch(ProcessHandle::isAlive)) {
                polling.cancel(false);
                poller.shutdown();
                finish(root.exitValue());
            }
        } catch (RuntimeException e) {
            log.error("Cannot follow the GazePlay 1.x processes", e);
            poller.shutdown();
            finish(-1);
        }
    }

    /**
     * Only the 1.x Java processes belong to the game: a browser or a file explorer opened by a game is
     * neither waited for nor stopped. A process whose command cannot be read is kept (safer to wait).
     */
    private boolean isGameProcess(ProcessHandle handle) {
        if (javaExecutable == null) {
            return true;
        }
        return handle.info().command().map(command -> javaExecutable.equals(realPath(Path.of(command))))
            .orElse(true);
    }

    /** The command of a process is its resolved executable (Linux /proc/<pid>/exe): compare real paths. */
    private static String realPath(Path path) {
        try {
            return path.toRealPath().toString();
        } catch (java.io.IOException e) {
            return path.toAbsolutePath().toString();
        }
    }

    private void finish(int code) {
        if (ended.complete(code)) {
            onEnded.accept(code);
        }
    }

    /** Asks every process of the tree to end (the game is stopped from GazePlay 2). */
    public void destroy() {
        if (ended.isDone()) {
            return;
        }
        destroyRequested = true;
        synchronized (known) {
            known.add(root.toHandle());
            root.toHandle().descendants().filter(this::isGameProcess).forEach(known::add);
            known.forEach(ProcessHandle::destroy);
        }
        // A 1.x game that ignores the request is stopped for good after a few seconds.
        try {
            forcedStop = poller.schedule(() -> {
                synchronized (known) {
                    known.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
                }
            }, 5, TimeUnit.SECONDS);
        } catch (java.util.concurrent.RejectedExecutionException e) {
            log.debug("The GazePlay 1.x processes have already ended", e);
        }
    }

    /** Whether {@link #destroy()} was called: the exit code then says nothing about a failure. */
    public boolean destroyRequested() {
        return destroyRequested;
    }

    /** Stops following the processes (they keep running). */
    @Override
    public void close() {
        if (forcedStop != null) {
            forcedStop.cancel(false);
        }
        polling.cancel(false);
        poller.shutdownNow();
    }
}
