package net.gazeplay.games.pianosight.logic;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * The notes of a MIDI song, read as v1 {@code MidiReader} did: from one track (the last non-empty one: v1 meant the
 * longest but never updated its maximum), only the {@code NOTE_ON} messages of channel 0, one note per tick (the first
 * one), velocity ignored. MIDI files are data: no MIDI device is opened here.
 */
public final class Song {

    private static final int NOTE_ON = 0x90;

    private final long[] ticks;
    private final int[] keys;
    /** Whether each event is a {@code NOTE_ON} of channel 0. */
    private final boolean[] notes;

    private int index = -1;
    private long previousTick = -1;
    private int key = -1;

    Song(long[] ticks, int[] keys, boolean[] notes) {
        this.ticks = ticks.clone();
        this.keys = keys.clone();
        this.notes = notes.clone();
    }

    /** Reads a standard MIDI file. */
    public static Song read(byte[] midi) throws InvalidMidiDataException, IOException {
        return read(new ByteArrayInputStream(midi));
    }

    /** Reads a standard MIDI file. */
    public static Song read(InputStream midi) throws InvalidMidiDataException, IOException {
        return of(MidiSystem.getSequence(midi));
    }

    /** The song of {@code sequence}, from the track v1 chose. */
    public static Song of(Sequence sequence) {
        Track[] tracks = sequence.getTracks();
        if (tracks.length == 0) {
            throw new IllegalArgumentException("A MIDI sequence without tracks");
        }
        // v1: "if (max < size) maxIndex = i" with max staying 0: the last track that has events.
        int chosen = 0;
        for (int i = 0; i < tracks.length; i++) {
            if (tracks[i].size() > 0) {
                chosen = i;
            }
        }
        Track track = tracks[chosen];
        long[] ticks = new long[track.size()];
        int[] keys = new int[track.size()];
        boolean[] notes = new boolean[track.size()];
        for (int i = 0; i < track.size(); i++) {
            MidiEvent event = track.get(i);
            ticks[i] = event.getTick();
            if (event.getMessage() instanceof ShortMessage message && message.getCommand() == NOTE_ON
                && message.getChannel() == 0) {
                notes[i] = true;
                keys[i] = message.getData1();
            }
        }
        return new Song(ticks, keys, notes);
    }

    /**
     * Number of notes of the song (v1 {@code getTrackSize}, the goals to reach): the notes {@link #nextNote} returns,
     * except one on the very last event of the track (v1 stopped one event early; that event is normally the end of
     * the track).
     */
    public int noteCount() {
        int count = 0;
        long previous = -1;
        for (int i = 0; i + 1 < ticks.length; i++) {
            if (notes[i] && previous != ticks[i]) {
                count++;
                previous = ticks[i];
            }
        }
        return count;
    }

    /**
     * Moves to the next note and returns its pitch class (MIDI key modulo 12, 0 = C), or -1 at the end of the song
     * (v1 {@code nextNote}).
     */
    public int nextNote() {
        while (index + 1 < ticks.length) {
            index++;
            if (notes[index] && previousTick != ticks[index]) {
                previousTick = ticks[index];
                key = keys[index];
                return key % 12;
            }
        }
        return -1;
    }

    /** MIDI key of the current note, -1 before the first one (v1 {@code getKey}). */
    public int key() {
        return key;
    }
}
