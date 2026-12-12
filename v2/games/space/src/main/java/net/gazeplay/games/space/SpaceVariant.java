package net.gazeplay.games.space;

/** v1 {@code SpaceGameVariant}, same order: how long the spaceship's shots take to cross the screen. */
public enum SpaceVariant {
    /** Fast shots: 0.5 s. */
    EASY(500),
    /** 2 s. */
    NORMAL(2000),
    /** Slow shots: 4 s. */
    HARD(4000);

    private final long shotMillis;

    SpaceVariant(long shotMillis) {
        this.shotMillis = shotMillis;
    }

    long shotMillis() {
        return shotMillis;
    }
}
