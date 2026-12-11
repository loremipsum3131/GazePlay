package net.gazeplay.core.session;

import javafx.beans.value.ChangeListener;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import net.gazeplay.sdk.Keyboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * {@link Keyboard} of a game: event filters on the scene of the game area, installed at the first registration,
 * moved when the area changes scene, removed when the scope closes. Keys in {@code reserved} (the application's quit
 * key) are never delivered. JavaFX thread.
 */
final class SceneKeyboard implements Keyboard {

    private static final Logger log = LoggerFactory.getLogger(SceneKeyboard.class);

    private final Node area;
    private final DefaultGameScope scope;
    private final Supplier<Set<KeyCode>> reserved;
    private final Map<KeyCode, List<KeyHandler>> handlers = new EnumMap<>(KeyCode.class);
    private final EventHandler<KeyEvent> filter = this::dispatch;
    private final ChangeListener<Scene> sceneChange = (observable, before, after) -> attach(after);
    private Scene attached;
    private boolean installed;

    SceneKeyboard(Node area, DefaultGameScope scope, Supplier<Set<KeyCode>> reserved) {
        this.area = Objects.requireNonNull(area, "area");
        this.scope = Objects.requireNonNull(scope, "scope");
        this.reserved = Objects.requireNonNull(reserved, "reserved");
    }

    @Override
    public KeyRegistration onKey(KeyCode key, KeyHandler handler) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(handler, "handler");
        scope.ensureOpen();
        if (reserved.get().contains(key)) {
            log.warn("The game listens to {}, the quit key of the application: it will never receive it", key);
        }
        install();
        handlers.computeIfAbsent(key, k -> new ArrayList<>()).add(handler);
        Runnable[] release = new Runnable[1];
        release[0] = () -> {
            scope.remove(release[0]);
            List<KeyHandler> list = handlers.get(key);
            if (list != null) {
                list.remove(handler);
            }
        };
        scope.add(release[0]);
        return release[0]::run;
    }

    private void install() {
        if (!installed) {
            installed = true;
            scope.listen(area.sceneProperty(), sceneChange);
            attach(area.getScene());
            scope.add(() -> {
                attach(null);
                handlers.clear();
            });
        }
    }

    private void attach(Scene scene) {
        if (attached != null) {
            attached.removeEventFilter(KeyEvent.KEY_PRESSED, filter);
            attached.removeEventFilter(KeyEvent.KEY_RELEASED, filter);
        }
        attached = scene;
        if (scene != null) {
            scene.addEventFilter(KeyEvent.KEY_PRESSED, filter);
            scene.addEventFilter(KeyEvent.KEY_RELEASED, filter);
        }
    }

    private void dispatch(KeyEvent event) {
        KeyCode code = event.getCode();
        if (reserved.get().contains(code)) {
            return;
        }
        List<KeyHandler> list = handlers.get(code);
        if (list == null || list.isEmpty()) {
            return;
        }
        boolean pressed = event.getEventType() == KeyEvent.KEY_PRESSED;
        for (KeyHandler handler : List.copyOf(list)) {
            try {
                handler.handle(pressed);
            } catch (RuntimeException e) {
                log.error("Error in a key handler of the game", e);
            }
        }
    }
}
