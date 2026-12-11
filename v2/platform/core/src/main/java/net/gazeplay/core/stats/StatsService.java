package net.gazeplay.core.stats;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Statistics of the current profile, off the JavaFX thread: one background thread runs, in order, every
 * write, read, export and deletion of the {@link StatsDirectory}, so that a game saved just before a deletion
 * is deleted too, and an export never sees a half-deleted directory. Results come back as futures; callers
 * on the JavaFX thread hand them back with {@code Platform.runLater}.
 * <p>
 * {@link #close()} lets the pending writes finish (a few seconds at most) before the application exits.
 */
public final class StatsService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(StatsService.class);
    private static final long CLOSE_TIMEOUT_SECONDS = 10;

    private final StatsDirectory directory;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "gazeplay-statistics");
        // Not a daemon: a game saved while the application exits is still written; close() bounds the wait.
        thread.setDaemon(false);
        return thread;
    });

    public StatsService(StatsDirectory directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    public StatsDirectory directory() {
        return directory;
    }

    /** Saves a finished game. Failures are logged: the game is over, nobody waits for its statistics. */
    public CompletableFuture<Path> save(SessionRecord record) {
        return submit(() -> directory.save(record)).whenComplete((path, failure) -> {
            if (failure != null) {
                log.error("Cannot save the statistics of {}", record.gameName(), failure);
            }
        });
    }

    /** Summaries of the profile's games, most recent first. */
    public CompletableFuture<List<StatsDirectory.StoredSession>> list() {
        return submit(directory::list);
    }

    /** One game with its positions. */
    public CompletableFuture<SessionRecord> load(Path file) {
        return submit(() -> directory.load(file));
    }

    /** Exports the profile's statistics into the zip {@code target}; completes with the number of files. */
    public CompletableFuture<Integer> exportZip(Path target) {
        return submit(() -> directory.exportZip(target));
    }

    /** Deletes the profile's statistics; completes with the number of files deleted. */
    public CompletableFuture<Integer> deleteAll() {
        return submit(directory::deleteAll);
    }

    /** Runs a computation on the statistics thread (heat maps: never on the JavaFX thread). */
    public <T> CompletableFuture<T> submit(Callable<T> task) {
        CompletableFuture<T> result = new CompletableFuture<>();
        try {
            executor.execute(() -> {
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

    /** Refuses new work and waits (bounded) for the pending writes. */
    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("Statistics still being written after {} s: abandoned", CLOSE_TIMEOUT_SECONDS);
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
