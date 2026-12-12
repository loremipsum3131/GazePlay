package net.gazeplay.core.stats;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Statistics of the current profile, off the JavaFX thread, on two background threads:
 * <ul>
 *   <li>writes ({@link #save}, {@link #exportZip}, {@link #deleteAll}, {@link #purge}) run in order on their own thread, so
 *       that a game saved just before a deletion is deleted too, and an export never sees a half-deleted
 *       directory; {@link #close()} waits for them;</li>
 *   <li>reads ({@link #list}, {@link #load}, {@link #submit}) run on another thread and can be cancelled
 *       ({@link #cancelReads()}, when the statistics screen closes): a long listing never delays the save of
 *       a game.</li>
 * </ul>
 * Results come back as futures; callers on the JavaFX thread hand them back with {@code Platform.runLater}.
 */
public final class StatsService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(StatsService.class);
    /** How long {@link #close()} waits for the pending writes (a save takes milliseconds, an export longer). */
    private static final long CLOSE_TIMEOUT_SECONDS = 30;

    private final StatsDirectory directory;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "gazeplay-statistics-writer");
        // Not a daemon: a game saved while the application exits is still written; close() waits for it.
        thread.setDaemon(false);
        return thread;
    });
    private final ExecutorService reader = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "gazeplay-statistics");
        // A daemon: a read is never worth delaying the exit.
        thread.setDaemon(true);
        return thread;
    });
    /** Reads submitted and not finished yet, with their result: cancelled by {@link #cancelReads()}. */
    private final Map<FutureTask<Void>, CompletableFuture<?>> reads = new ConcurrentHashMap<>();

    public StatsService(StatsDirectory directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    public StatsDirectory directory() {
        return directory;
    }

    /** Saves a finished game. Failures are logged: the game is over, nobody waits for its statistics. */
    public CompletableFuture<Path> save(SessionRecord record) {
        return write(() -> directory.save(record)).whenComplete((path, failure) -> {
            if (failure != null) {
                log.error("Cannot save the statistics of {}", record.gameName(), failure);
            }
        });
    }

    /**
     * Writes the report of a game ({@link net.gazeplay.sdk.Report}, ADR-0015) next to its sessions, in order with the
     * other writes (a deletion asked for afterwards deletes it too). Failures are logged.
     */
    public CompletableFuture<Path> saveReport(String legacyName, String gameId, java.time.OffsetDateTime time,
                                              String csv) {
        return write(() -> directory.saveReport(legacyName, gameId, time, csv)).whenComplete((path, failure) -> {
            if (failure != null) {
                log.error("Cannot save the report of {}", gameId, failure);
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
        return write(() -> directory.exportZip(target));
    }

    /** Deletes the profile's statistics; completes with the number of files deleted. */
    public CompletableFuture<Integer> deleteAll() {
        return write(directory::deleteAll);
    }

    /**
     * Deletes the v2 sessions older than {@code policy}'s retention ({@code STATS_RETENTION_DAYS}, ADR-0012), on the
     * writing thread, after the writes already asked for; v1 files are never deleted. Does nothing when the
     * retention is unlimited. Completes with the number of files deleted; failures are logged.
     */
    public CompletableFuture<Integer> purge(StatsPolicy policy) {
        return purge(policy, Instant.now());
    }

    /** {@link #purge(StatsPolicy)} at {@code now} (tests). */
    CompletableFuture<Integer> purge(StatsPolicy policy, Instant now) {
        Objects.requireNonNull(policy, "policy");
        if (!policy.purges()) {
            return CompletableFuture.completedFuture(0);
        }
        Instant cutoff = now.minus(Duration.ofDays(policy.retentionDays()));
        log.info("Deleting the statistics of {} older than {} days", directory.path(), policy.retentionDays());
        return write(() -> directory.purgeSessionsBefore(cutoff)).whenComplete((count, failure) -> {
            if (failure != null) {
                log.error("Cannot delete the old statistics of {}", directory.path(), failure);
            }
        });
    }

    /**
     * Runs a read or a computation on the reading thread (heat maps: never on the JavaFX thread). It is
     * interrupted, and its future cancelled, by {@link #cancelReads()} and {@link #close()}.
     */
    @SuppressWarnings("FutureReturnValueIgnored") // only forgets the read once done
    public <T> CompletableFuture<T> submit(Callable<T> task) {
        CompletableFuture<T> result = new CompletableFuture<>();
        FutureTask<Void> run = new FutureTask<>(() -> {
            complete(result, task);
            return null;
        });
        reads.put(run, result);
        result.whenComplete((value, failure) -> reads.remove(run));
        try {
            reader.execute(() -> {
                try {
                    run.run();
                } finally {
                    reads.remove(run);
                }
            });
        } catch (RejectedExecutionException e) {
            result.completeExceptionally(e);
        }
        return result;
    }

    /** Cancels the reads pending or running (interrupting them): their futures complete as cancelled. */
    public void cancelReads() {
        reads.forEach((run, result) -> {
            // The future first: the interrupted read would otherwise complete it with its InterruptedException.
            result.cancel(false);
            run.cancel(true);
        });
    }

    private <T> CompletableFuture<T> write(Callable<T> task) {
        CompletableFuture<T> result = new CompletableFuture<>();
        try {
            writer.execute(() -> complete(result, task));
        } catch (RejectedExecutionException e) {
            result.completeExceptionally(e);
        }
        return result;
    }

    private static <T> void complete(CompletableFuture<T> result, Callable<T> task) {
        try {
            result.complete(task.call());
        } catch (Exception | Error e) {
            result.completeExceptionally(e);
        }
    }

    /** Cancels the reads, refuses new work and waits (bounded) for the pending writes. */
    @Override
    public void close() {
        cancelReads();
        reader.shutdownNow();
        writer.shutdown();
        try {
            if (!writer.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("Statistics still being written after {} s: abandoned", CLOSE_TIMEOUT_SECONDS);
                writer.shutdownNow();
            }
        } catch (InterruptedException e) {
            writer.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
