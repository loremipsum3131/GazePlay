package net.gazeplay.sdk;

/** Sound effects, played at the user's effects volume. */
public interface Audio {

    /** Plays a short sound of the game (for example {@code "sounds/pop.mp3"}). */
    void play(String path);

    /**
     * Plays a note of the Java software synthesizer (v1 pianosight played its notes with {@code javax.sound.midi}):
     * General MIDI {@code program} (0 = acoustic grand piano) and {@code key} (60 = middle C), with the v1 velocity
     * (100) at the user's effects volume, released after {@link #NOTE_LENGTH}. The synthesizer is opened in the
     * background at the first note (that note may come a little late) and closed when the game ends; all MIDI calls
     * run off the JavaFX thread. Without a sound device the notes are silent (logged once).
     *
     * @throws IllegalArgumentException when {@code program} or {@code key} is outside 0..127
     */
    void note(int program, int key);

    /** How long a {@link #note} is held before it is released (its sound then fades as the instrument does). */
    java.time.Duration NOTE_LENGTH = java.time.Duration.ofSeconds(2);

    /**
     * Pauses the application's background music until the game ends (v1 soundsoflife and whereisit "sounds": their
     * own sounds must be heard alone). Calling it again does nothing; the music resumes by itself after the game.
     * The application plays no background music yet (ROADMAP): until it does, nothing is paused.
     */
    void pauseBackgroundMusic();
}
