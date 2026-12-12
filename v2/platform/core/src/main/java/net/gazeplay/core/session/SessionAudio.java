package net.gazeplay.core.session;

import net.gazeplay.sdk.Audio;

import java.util.Objects;

/**
 * {@link Audio} of a game session: sound effects ({@link ClipAudio}), MIDI notes ({@link MidiNotes}) and the pause of
 * the background music, all released when the session ends ({@link #close()}).
 */
final class SessionAudio implements Audio {

    private final ClipAudio clips;
    private final MidiNotes notes;
    private BackgroundMusic music = BackgroundMusic.NONE;
    private Runnable resumeMusic;
    private boolean closed;

    SessionAudio(ClipAudio clips, MidiNotes notes) {
        this.clips = clips;
        this.notes = notes;
    }

    /** The application's background music (before the game starts). */
    void setBackgroundMusic(BackgroundMusic music) {
        this.music = Objects.requireNonNull(music, "music");
    }

    @Override
    public void play(String path) {
        clips.play(path);
    }

    @Override
    public void note(int program, int key) {
        notes.note(program, key);
    }

    @Override
    public void pauseBackgroundMusic() {
        if (!closed && resumeMusic == null) {
            resumeMusic = Objects.requireNonNull(music.pause(), "resume");
        }
    }

    /** Whether the game paused the background music and it has not resumed yet. */
    boolean backgroundMusicPaused() {
        return resumeMusic != null;
    }

    /** Stops the sounds and notes and resumes the background music. */
    void close() {
        closed = true;
        clips.stopAll();
        notes.close();
        if (resumeMusic != null) {
            Runnable resume = resumeMusic;
            resumeMusic = null;
            resume.run();
        }
    }
}
