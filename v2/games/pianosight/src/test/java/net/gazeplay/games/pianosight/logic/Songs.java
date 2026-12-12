package net.gazeplay.games.pianosight.logic;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** MIDI songs for the tests. */
public final class Songs {

    private Songs() {
    }

    /** A sequence of one track whose notes ({@code NOTE_ON}, channel 0) have the given keys, one per tick of 10. */
    public static Sequence sequence(int... keys) {
        try {
            Sequence sequence = new Sequence(Sequence.PPQ, 24);
            Track track = sequence.createTrack();
            for (int i = 0; i < keys.length; i++) {
                track.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_ON, 0, keys[i], 100), 10L * i));
                track.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_OFF, 0, keys[i], 0), 10L * i + 5));
            }
            return sequence;
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException(e);
        }
    }

    /** {@link #sequence} as a standard MIDI file. */
    public static byte[] file(int... keys) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MidiSystem.write(sequence(keys), 0, out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
