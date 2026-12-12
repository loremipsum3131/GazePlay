package net.gazeplay.core.session;

import net.gazeplay.sdk.Audio;

/**
 * {@link Audio} for a screen of the application outside a game (BlooBloop Studio): the MIDI notes of the game
 * sessions ({@link MidiNotes}: synthesizer opened in the background at the first note, every MIDI call off the
 * JavaFX thread), at the user's effects volume; no sound files. {@link #close()} releases the synthesizer.
 */
public final class MidiAudio implements Audio, AutoCloseable {

    private final MidiNotes notes;

    /** @param volume effects volume of the user, 0..1 (0: every note is ignored) */
    public MidiAudio(double volume) {
        this(new MidiNotes(volume));
    }

    MidiAudio(MidiNotes notes) {
        this.notes = notes;
    }

    /** No sound files here: does nothing. */
    @Override
    public void play(String path) {
        // Only notes outside a game.
    }

    @Override
    public void note(int program, int key) {
        notes.note(program, key);
    }

    /** No background music to pause outside a game. */
    @Override
    public void pauseBackgroundMusic() {
        // Nothing to pause.
    }

    /** Releases the synthesizer (in the background); later notes are ignored. JavaFX thread. */
    @Override
    public void close() {
        notes.close();
    }
}
