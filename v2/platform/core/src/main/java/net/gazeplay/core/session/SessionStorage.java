package net.gazeplay.core.session;

import javafx.application.Platform;
import net.gazeplay.core.data.GameDataStore;
import net.gazeplay.sdk.GameStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * {@link GameStorage} of a game session: the profile's {@link GameDataStore} for this game, or, without one (tests,
 * game harness), texts kept in memory for the session only. Results come back on the JavaFX thread while the session
 * is open.
 */
final class SessionStorage implements GameStorage {

    private static final Logger log = LoggerFactory.getLogger(SessionStorage.class);

    private final String gameId;
    private final BooleanSupplier open;
    private GameDataStore store;
    /** Without a store: nothing written to disk. */
    private final Map<String, String> memory = new HashMap<>();

    SessionStorage(String gameId, BooleanSupplier open) {
        this.gameId = gameId;
        this.open = open;
    }

    void setStore(GameDataStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    @Override
    public void load(String key, Consumer<Optional<String>> then) {
        Objects.requireNonNull(then, "then");
        checkKey(key);
        if (store == null) {
            deliver(CompletableFuture.completedFuture(Optional.ofNullable(memory.get(key))), then);
        } else {
            deliver(store.load(gameId, key), then);
        }
    }

    @Override
    @SuppressWarnings("FutureReturnValueIgnored") // GameDataStore.save logs its failures
    public void save(String key, String text) {
        checkKey(key);
        Objects.requireNonNull(text, "text");
        if (text.length() > MAX_CHARS) {
            throw new IllegalArgumentException("Text longer than " + MAX_CHARS + " characters");
        }
        if (store == null) {
            memory.put(key, text);
        } else {
            store.save(gameId, key, text);
        }
    }

    @Override
    public void loadV1Statistics(String folder, String fileName, Consumer<Optional<String>> then) {
        Objects.requireNonNull(then, "then");
        for (String name : new String[] {folder, fileName}) {
            if (name == null || !V1_NAME_PATTERN.matcher(name).matches()) {
                throw new IllegalArgumentException("Invalid v1 name (" + V1_NAME_PATTERN + "): " + name);
            }
        }
        deliver(store == null ? CompletableFuture.completedFuture(Optional.empty())
            : store.loadV1Statistics(folder, fileName), then);
    }

    private static void checkKey(String key) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid key (" + KEY_PATTERN + "): " + key);
        }
    }

    /** Hands the result to the game on the JavaFX thread, later (never during the call), while the game is on. */
    @SuppressWarnings("FutureReturnValueIgnored") // the result is handed over in the callback
    private void deliver(CompletableFuture<Optional<String>> result, Consumer<Optional<String>> then) {
        result.whenComplete((value, failure) -> Platform.runLater(() -> {
            if (!open.getAsBoolean()) {
                return;
            }
            try {
                then.accept(failure == null ? value : Optional.empty());
            } catch (RuntimeException e) {
                log.error("Error in the game while receiving its saved data", e);
            }
        }));
    }
}
