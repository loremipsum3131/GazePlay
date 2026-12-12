package net.gazeplay.games.simon.logic;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Timing of the computer's turn, as perceived by the player in v1.
 *
 * <h2>Equivalence with v1</h2>
 * v1 ({@code Borne.generateBorne}) ran an endless 16 ms {@code Timeline}. While the computer played, every tick
 * started a new 3 s {@code Timeline} whose end set {@code lastNotePlayer}; the notes were only played once that
 * flag was set, one at a time: {@code playSongAnimation} cleared {@code nextNote}, lit the pad (opacity 0.6) and
 * played its note, unlit it 2 s later, then set {@code nextNote} 1 s after that. The flag stayed set until the
 * last note had been started; the pads were enabled at the first tick where {@code nextNote} was set again. What
 * the player perceives, which this class reproduces:
 * <ul>
 *   <li>{@link #LEAD_IN} (3 s) between the start of the computer's turn (the evaluation of the player's turn, or
 *       the start of the game) and its first note: the first 3 s {@code Timeline} is started by the first tick of
 *       the turn. The 3 s timelines started during the previous turn have all ended by then (the player's turn
 *       starts 3 s after the last of them was started and lasts at least one fixation), so they never shorten
 *       this wait.</li>
 *   <li>Each note: pad lit and note played for {@link #NOTE_LIT} (2 s), then {@link #NOTE_GAP} (1 s) before the
 *       next note: a note every 3 s.</li>
 *   <li>The player's turn starts {@link #NOTE_GAP} after the last note is unlit, i.e. 3 s after it started. With
 *       an empty sequence (copy mode, first turn), the player plays at once.</li>
 * </ul>
 * The v1 times were late by up to one or two ticks (16 to 32 ms, plus the frame rate of the timelines); this
 * class gives the nominal times.
 */
public final class ComputerTurn {

    /** Wait before the first note of a turn. */
    public static final Duration LEAD_IN = Duration.ofSeconds(3);
    /** Time a pad stays lit while the computer plays its note. */
    public static final Duration NOTE_LIT = Duration.ofSeconds(2);
    /** Time between a pad being unlit and the next note (or the player's turn). */
    public static final Duration NOTE_GAP = Duration.ofSeconds(1);
    /** Time the right or wrong picture stays on screen after a turn (v1 {@code playSuccessAnimation}). */
    public static final Duration FEEDBACK = Duration.ofSeconds(2);

    /** What happens at a step of the turn. */
    public enum Kind {
        /** The pad of note {@code index} lights up and plays its note. */
        NOTE_ON,
        /** The pad of note {@code index} goes back to normal. */
        NOTE_OFF,
        /** The pads are enabled: the player plays. */
        PLAYER_TURN
    }

    /**
     * A step of the computer's turn.
     *
     * @param at    time from the start of the turn
     * @param kind  what happens
     * @param index index of the note in the sequence ({@code -1} for {@link Kind#PLAYER_TURN})
     */
    public record Step(Duration at, Kind kind, int index) {
    }

    private ComputerTurn() {
    }

    /** The steps of a turn playing {@code notes} notes, in time order. */
    public static List<Step> plan(int notes) {
        if (notes < 0) {
            throw new IllegalArgumentException("notes must not be negative: " + notes);
        }
        List<Step> steps = new ArrayList<>();
        if (notes == 0) {
            steps.add(new Step(Duration.ZERO, Kind.PLAYER_TURN, -1));
            return steps;
        }
        Duration period = NOTE_LIT.plus(NOTE_GAP);
        for (int index = 0; index < notes; index++) {
            Duration on = LEAD_IN.plus(period.multipliedBy(index));
            steps.add(new Step(on, Kind.NOTE_ON, index));
            steps.add(new Step(on.plus(NOTE_LIT), Kind.NOTE_OFF, index));
        }
        steps.add(new Step(LEAD_IN.plus(period.multipliedBy(notes)), Kind.PLAYER_TURN, -1));
        return steps;
    }
}
