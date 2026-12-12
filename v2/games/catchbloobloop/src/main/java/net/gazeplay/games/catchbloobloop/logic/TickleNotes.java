package net.gazeplay.games.catchbloobloop.logic;

import java.util.List;

/**
 * The little notes of a tickle: a rising major arpeggio, one note each time the fixation gauge passes a step, and
 * a four-note fanfare when BlooBloop is caught. General MIDI programs (0-based), played by
 * {@code ctx.audio().note}: soft and bright instruments, no laughter.
 */
public final class TickleNotes {

    /** General MIDI 9, Celesta (0-based 8): the tickle notes. */
    public static final int TICKLE_PROGRAM = 8;
    /** General MIDI 10, Glockenspiel (0-based 9): the fanfare. */
    public static final int FANFARE_PROGRAM = 9;
    /** C6, E6, G6, C7: one note per step of the gauge. */
    public static final List<Integer> TICKLE_KEYS = List.of(84, 88, 91, 96);
    /** C6, E6, G6, C7 (rising), played 110 ms apart. */
    public static final List<Integer> FANFARE_KEYS = List.of(84, 88, 91, 96);
    /** Time between two notes of the fanfare. */
    public static final int FANFARE_STEP_MILLIS = 110;

    private int played;

    /**
     * The keys to play now that the fixation has reached {@code progress} (0 to 1): the notes of the steps passed
     * since the last call. Step {@code i} (0-based) is passed at {@code (i + 1) / (notes + 1)}, so the last note comes
     * before the catch.
     */
    public List<Integer> reached(double progress) {
        int due = 0;
        while (due < TICKLE_KEYS.size() && progress >= (due + 1.0) / (TICKLE_KEYS.size() + 1)) {
            due++;
        }
        if (due <= played) {
            return List.of();
        }
        List<Integer> keys = TICKLE_KEYS.subList(played, due);
        played = due;
        return keys;
    }

    /** The tickle stopped (or a new one starts): the arpeggio starts again from its first note. */
    public void reset() {
        played = 0;
    }
}
