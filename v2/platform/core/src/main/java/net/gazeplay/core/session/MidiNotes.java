package net.gazeplay.core.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Synthesizer;
import java.time.Duration;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Notes of the Java software synthesizer ({@code javax.sound.midi}, module {@code java.desktop}, already in the
 * runtime image), for {@link net.gazeplay.sdk.Audio#note}. v1 pianosight opened the synthesizer on the JavaFX thread
 * and never closed it; here it is opened on a background thread at the first note, every MIDI call runs on that
 * thread, and {@link #close()} releases it when the game ends.
 */
final class MidiNotes {

    private static final Logger log = LoggerFactory.getLogger(MidiNotes.class);
    /** v1 {@code Instru.noteOn} velocity. */
    static final int VELOCITY = 100;
    private static final int VOLUME_CONTROLLER = 7;

    /** What the notes are played on: the Java synthesizer, or a fake in tests. */
    interface Output {
        /** Opens the output; blocking (opens the sound device). */
        void open() throws MidiUnavailableException;

        void program(int program);

        void volume(int value);

        void noteOn(int key, int velocity);

        void noteOff(int key);

        void close();
    }

    private final double volume;
    private final java.util.function.Supplier<Output> outputs;
    private final Duration noteLength;
    private ScheduledExecutorService thread;
    /** Touched on the MIDI thread only. */
    private Output output;
    private boolean unavailable;
    private int program = -1;
    private boolean closed;

    MidiNotes(double volume) {
        this(volume, MidiNotes::synthesizer, net.gazeplay.sdk.Audio.NOTE_LENGTH);
    }

    MidiNotes(double volume, java.util.function.Supplier<Output> outputs, Duration noteLength) {
        this.volume = volume;
        this.outputs = outputs;
        this.noteLength = noteLength;
    }

    /** JavaFX thread. */
    @SuppressWarnings("FutureReturnValueIgnored") // the release is cancelled by close(), nobody waits for it
    void note(int program, int key) {
        if (program < 0 || program > 127 || key < 0 || key > 127) {
            throw new IllegalArgumentException("MIDI program and key must be 0..127: " + program + ", " + key);
        }
        if (closed || volume <= 0) {
            return;
        }
        try {
            ScheduledExecutorService midi = thread();
            midi.execute(() -> play(program, key));
            midi.schedule(() -> release(key), noteLength.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            log.debug("Note ignored: the game has ended");
        }
    }

    private ScheduledExecutorService thread() {
        if (thread == null) {
            ScheduledThreadPoolExecutor midi = new ScheduledThreadPoolExecutor(1, task -> {
                Thread worker = new Thread(task, "gazeplay-midi");
                worker.setDaemon(true);
                return worker;
            });
            midi.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
            thread = midi;
        }
        return thread;
    }

    /** MIDI thread. */
    private void play(int newProgram, int key) {
        Output out = output();
        if (out == null) {
            return;
        }
        try {
            if (newProgram != program) {
                out.program(newProgram);
                program = newProgram;
            }
            out.noteOn(key, VELOCITY);
        } catch (RuntimeException e) {
            log.warn("Cannot play a MIDI note", e);
        }
    }

    /** MIDI thread. */
    private void release(int key) {
        if (output != null) {
            try {
                output.noteOff(key);
            } catch (RuntimeException e) {
                log.debug("Cannot release a MIDI note", e);
            }
        }
    }

    /** MIDI thread: the output, opened at the first note; null when no synthesizer is available (logged once). */
    private Output output() {
        if (output == null && !unavailable) {
            Output candidate = outputs.get();
            try {
                candidate.open();
                // The effects volume of the user, as the other sounds (v1 played the notes at full volume).
                candidate.volume((int) Math.round(127 * Math.clamp(volume, 0, 1)));
                output = candidate;
            } catch (MidiUnavailableException | RuntimeException e) {
                unavailable = true;
                log.warn("No MIDI synthesizer: notes are silent", e);
            }
        }
        return output;
    }

    /** Releases the synthesizer (in the background) and ignores later notes. JavaFX thread. */
    void close() {
        closed = true;
        if (thread != null) {
            // On the MIDI thread, after the notes already asked for: closing the synthesizer closes the sound device,
            // never on the JavaFX thread. The pending releases are dropped (closing silences every note).
            thread.execute(() -> {
                if (output != null) {
                    try {
                        output.close();
                    } catch (RuntimeException e) {
                        log.debug("Cannot close the MIDI synthesizer", e);
                    }
                    output = null;
                }
            });
            thread.shutdown();
        }
    }

    /** Whether the MIDI thread has ended after {@link #close()} (tests). */
    boolean awaitClosed(Duration timeout) throws InterruptedException {
        return thread == null || thread.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Opens the JDK's default synthesizer (the software one, Gervill) on its first channel. */
    static Output synthesizer() {
        return new Output() {
            private Synthesizer synthesizer;
            private MidiChannel channel;

            @Override
            public void open() throws MidiUnavailableException {
                synthesizer = MidiSystem.getSynthesizer();
                synthesizer.open();
                channel = synthesizer.getChannels()[0];
            }

            @Override
            public void program(int program) {
                channel.programChange(program);
            }

            @Override
            public void volume(int value) {
                channel.controlChange(VOLUME_CONTROLLER, value);
            }

            @Override
            public void noteOn(int key, int velocity) {
                channel.noteOn(key, velocity);
            }

            @Override
            public void noteOff(int key) {
                channel.noteOff(key);
            }

            @Override
            public void close() {
                synthesizer.close();
            }
        };
    }
}
