package net.gazeplay.sdk.testkit;

import javafx.application.Platform;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Starts the JavaFX toolkit once per test JVM and runs code on its thread. JavaFX 25 has no headless
 * platform: tests using it are tagged {@code fx} and need a display (xvfb-run in CI).
 */
public final class FxToolkit {

    private static boolean started;

    private FxToolkit() {
    }

    /** Starts the toolkit if needed; it stays alive until the JVM exits. */
    public static synchronized void ensureStarted() {
        if (started) {
            return;
        }
        CompletableFuture<Void> ready = new CompletableFuture<>();
        try {
            Platform.startup(() -> ready.complete(null));
        } catch (IllegalStateException alreadyStarted) {
            ready.complete(null);
        }
        Platform.setImplicitExit(false);
        await(ready);
        started = true;
    }

    /** Runs {@code action} on the JavaFX thread and returns its result. */
    public static <T> T call(Callable<T> action) {
        ensureStarted();
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(action.call());
            } catch (Exception | AssertionError e) {
                result.completeExceptionally(e);
            }
        });
        return await(result);
    }

    /** Runs {@code action} on the JavaFX thread and waits for it. */
    public static void run(Runnable action) {
        call(() -> {
            action.run();
            return null;
        });
    }

    private static <T> T await(CompletableFuture<T> future) {
        try {
            return future.get(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (e.getCause() instanceof AssertionError assertion) {
                throw assertion;
            }
            throw new IllegalStateException(e.getCause());
        } catch (TimeoutException e) {
            throw new IllegalStateException("JavaFX did not answer within 30 s", e);
        }
    }
}
