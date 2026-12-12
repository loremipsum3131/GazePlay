package net.gazeplay.games.follow;

import net.gazeplay.games.follow.logic.Level;

/**
 * v1 {@code FollowGameVariant}, same order. Labels: {@code variant.<NAME>} (v1 keys KeyEasy, Key, Coin).
 */
public enum FollowVariant {
    FKEYEASY(Level.KEY_EASY),
    FKEY(Level.KEY),
    FCOIN(Level.COIN);

    private final Level level;

    FollowVariant(Level level) {
        this.level = level;
    }

    Level level() {
        return level;
    }
}
