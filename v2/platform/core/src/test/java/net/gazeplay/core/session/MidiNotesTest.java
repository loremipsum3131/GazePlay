package net.gazeplay.core.session;

import org.junit.jupiter.api.Test;

import javax.sound.midi.MidiUnavailableException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** {@code audio().note}: synthesizer opened off the calling thread at the first note, released at the end. */
class MidiNotesTest {

    /** Records what is played, and on which thread. */
    private static final class FakeOutput implements MidiNotes.Output {
        final List<String> calls = new CopyOnWriteArrayList<>();
        final List<String> threads = new CopyOnWriteArrayList<>();
        private final boolean unavailable;

        FakeOutput(boolean unavailable) {
            this.unavailable = unavailable;
        }

        private void record(String call) {
            calls.add(call);
            threads.add(Thread.currentThread().getName());
        }

        @Override
        public void open() throws MidiUnavailableException {
            record("open");
            if (unavailable) {
                throw new MidiUnavailableException("no sound device");
            }
        }

        @Override
        public void program(int program) {
            record("program " + program);
        }

        @Override
        public void volume(int value) {
            record("volume " + value);
        }

        @Override
        public void noteOn(int key, int velocity) {
            record("on " + key + " " + velocity);
        }

        @Override
        public void noteOff(int key) {
            record("off " + key);
        }

        @Override
        public void close() {
            record("close");
        }
    }

    private static void waitFor(List<String> calls, int size) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (calls.size() < size && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
    }

    @Test
    void opensAtTheFirstNoteOnItsOwnThreadAndReleasesEachNote() throws InterruptedException {
        FakeOutput output = new FakeOutput(false);
        MidiNotes notes = new MidiNotes(0.5, () -> output, Duration.ofMillis(50));
        assertThat(output.calls).isEmpty();

        notes.note(0, 60);
        notes.note(0, 64);
        notes.note(40, 67);
        waitFor(output.calls, 10);
        assertThat(output.calls).containsExactly("open", "volume 64", "program 0", "on 60 100", "on 64 100",
            "program 40", "on 67 100", "off 60", "off 64", "off 67");
        assertThat(output.threads).allMatch("gazeplay-midi"::equals);

        notes.close();
        assertThat(notes.awaitClosed(Duration.ofSeconds(5))).isTrue();
        assertThat(output.calls).last().isEqualTo("close");
        notes.note(0, 60);
        assertThat(output.calls).last().isEqualTo("close");
    }

    @Test
    void withoutSynthesizerNotesAreSilentAndOpenedOnce() throws InterruptedException {
        FakeOutput output = new FakeOutput(true);
        MidiNotes notes = new MidiNotes(0.5, () -> output, Duration.ofMillis(10));
        notes.note(0, 60);
        notes.note(0, 62);
        Thread.sleep(200);
        assertThat(output.calls).containsExactly("open");
        notes.close();
        assertThat(notes.awaitClosed(Duration.ofSeconds(5))).isTrue();
        assertThat(output.calls).containsExactly("open");
    }

    /**
     * The JDK's own software synthesizer is there (module java.desktop, in the runtime image). Not opened: the test
     * would play a note on the developer's speakers.
     */
    @Test
    void theJdkSynthesizerIsAvailable() throws MidiUnavailableException {
        assertThat(javax.sound.midi.MidiSystem.getSynthesizer()).isNotNull();
        assertThat(MidiNotes.synthesizer()).isNotNull();
    }

    @Test
    void mutedOrClosedNotesOpenNothingAndArgumentsAreChecked() throws InterruptedException {
        FakeOutput output = new FakeOutput(false);
        MidiNotes muted = new MidiNotes(0, () -> output, Duration.ofMillis(10));
        muted.note(0, 60);
        muted.close();
        assertThat(muted.awaitClosed(Duration.ofSeconds(1))).isTrue();
        assertThat(output.calls).isEmpty();
        assertThatThrownBy(() -> muted.note(128, 60)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> muted.note(0, -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
