package net.gazeplay.games.sprintfinish.logic;

/**
 * v1 {@code isKeyPressed}: once a helper key acts, the others are ignored until a helper key is released. It
 * belongs to the game, not to a level: v1 kept it when a level restarted.
 */
public final class KeyLatch {

    private boolean held;

    boolean held() {
        return held;
    }

    void set(boolean held) {
        this.held = held;
    }
}
