package net.gazeplay.sdk;

import javafx.scene.input.KeyCode;

/**
 * Keys of the keyboard, for the games that v1 also played with the keyboard (a caregiver, a switch emulating a key).
 * Events come from the scene of the game area, whatever node has the focus, and follow the game area if it moves to
 * another scene. The application's quit key ({@code QUIT_KEY}) is never delivered to a game: it always leaves the
 * game. Events are not consumed. Registrations are released when the game ends.
 */
public interface Keyboard {

    /**
     * Calls {@code handler} when {@code key} is pressed ({@code true}) or released ({@code false}). As with JavaFX
     * and v1, a key held down repeats its "pressed" events.
     */
    KeyRegistration onKey(KeyCode key, KeyHandler handler);

    /** Reaction to a key. */
    @FunctionalInterface
    interface KeyHandler {

        /** {@code pressed}: true when the key goes (or repeats) down, false when it is released. */
        void handle(boolean pressed);
    }

    /** Handle of a key registration; closing it stops the events. Closed automatically when the game ends. */
    interface KeyRegistration extends AutoCloseable {

        @Override
        void close();
    }
}
