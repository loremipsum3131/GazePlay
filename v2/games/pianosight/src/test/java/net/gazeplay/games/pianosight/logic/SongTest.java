package net.gazeplay.games.pianosight.logic;

import org.junit.jupiter.api.Test;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;
import java.io.IOException;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SongTest {

    @Test
    void givesThePitchClassOfEachNoteThenMinusOne() {
        Song song = Song.of(Songs.sequence(60, 62, 75));
        assertThat(song.key()).isEqualTo(-1);
        assertThat(song.nextNote()).isEqualTo(0);
        assertThat(song.key()).isEqualTo(60);
        assertThat(song.nextNote()).isEqualTo(2);
        assertThat(song.nextNote()).isEqualTo(3);
        assertThat(song.key()).isEqualTo(75);
        assertThat(song.nextNote()).isEqualTo(-1);
        assertThat(song.key()).isEqualTo(75);
        assertThat(song.noteCount()).isEqualTo(3);
    }

    @Test
    void keepsOneNotePerTickOnChannelZeroOnly() throws InvalidMidiDataException {
        Sequence sequence = new Sequence(Sequence.PPQ, 24);
        Track track = sequence.createTrack();
        track.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_ON, 0, 60, 100), 0));
        track.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_ON, 0, 64, 100), 0));
        track.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_ON, 1, 65, 100), 5));
        track.add(new MidiEvent(new ShortMessage(ShortMessage.PROGRAM_CHANGE, 0, 3, 0), 7));
        // v1: a NOTE_ON of velocity 0 is a note too.
        track.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_ON, 0, 67, 0), 10));
        Song song = Song.of(sequence);
        assertThat(song.noteCount()).isEqualTo(2);
        assertThat(song.nextNote()).isEqualTo(0);
        assertThat(song.nextNote()).isEqualTo(7);
        assertThat(song.nextNote()).isEqualTo(-1);
    }

    @Test
    void readsTheLastTrackThatHasEventsAsV1() throws InvalidMidiDataException {
        Sequence sequence = Songs.sequence(60, 62, 64, 65);
        Track second = sequence.createTrack();
        second.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_ON, 0, 71, 100), 0));
        Song song = Song.of(sequence);
        assertThat(song.nextNote()).isEqualTo(11);
        assertThat(song.nextNote()).isEqualTo(-1);
    }

    @Test
    void readsAMidiFile() throws Exception {
        Song song = Song.read(Songs.file(61, 63));
        assertThat(song.noteCount()).isEqualTo(2);
        assertThat(song.nextNote()).isEqualTo(1);
        try (InputStream river = SongTest.class.getResourceAsStream("/games/pianosight/songs/RIVER.mid")) {
            Song v1Song = Song.read(river);
            assertThat(v1Song.noteCount()).isPositive();
            assertThat(v1Song.nextNote()).isBetween(0, 11);
        }
    }

    @Test
    void refusesWhatIsNotMidi() {
        assertThatThrownBy(() -> Song.read(new byte[] {1, 2, 3, 4})).isInstanceOfAny(InvalidMidiDataException.class,
            IOException.class);
    }
}
