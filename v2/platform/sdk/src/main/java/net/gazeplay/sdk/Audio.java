package net.gazeplay.sdk;

/** Sound effects, played at the user's effects volume. */
public interface Audio {

    /** Plays a short sound of the game (for example {@code "sounds/pop.mp3"}). */
    void play(String path);
}
