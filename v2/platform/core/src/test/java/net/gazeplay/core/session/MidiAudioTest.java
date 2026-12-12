package net.gazeplay.core.session;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/** The notes of BlooBloop Studio: those of the game sessions, released on close (simulated output). */
class MidiAudioTest {

    private static final class Output implements MidiNotes.Output {
        final List<String> calls = new CopyOnWriteArrayList<>();

        @Override
        public void open() {
            calls.add("open");
        }

        @Override
        public void program(int program) {
            calls.add("program " + program);
        }

        @Override
        public void volume(int value) {
            calls.add("volume " + value);
        }

        @Override
        public void noteOn(int key, int velocity) {
            calls.add("on " + key);
        }

        @Override
        public void noteOff(int key) {
            calls.add("off " + key);
        }

        @Override
        public void close() {
            calls.add("close");
        }
    }

    @Test
    void notesGoToTheSynthesizerWhichIsReleasedOnClose() throws Exception {
        Output output = new Output();
        MidiNotes notes = new MidiNotes(0.5, () -> output, Duration.ofSeconds(10));
        MidiAudio audio = new MidiAudio(notes);
        audio.play("ignored.mp3");
        audio.pauseBackgroundMusic();
        audio.note(10, 74);
        audio.close();
        audio.note(10, 76);
        assertThat(notes.awaitClosed(Duration.ofSeconds(5))).isTrue();
        assertThat(output.calls).containsExactly("open", "volume 64", "program 10", "on 74", "close");
    }

    @Test
    void atVolumeZeroNothingIsOpened() throws Exception {
        Output output = new Output();
        MidiNotes notes = new MidiNotes(0, () -> output, Duration.ofMillis(10));
        MidiAudio audio = new MidiAudio(notes);
        audio.note(10, 74);
        audio.close();
        assertThat(notes.awaitClosed(Duration.ofSeconds(5))).isTrue();
        assertThat(output.calls).isEmpty();
    }
}
