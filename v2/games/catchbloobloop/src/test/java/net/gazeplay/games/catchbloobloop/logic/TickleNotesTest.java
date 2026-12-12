package net.gazeplay.games.catchbloobloop.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TickleNotesTest {

    @Test
    void theNotesRiseWithTheGaugeOneByOneAndAllBeforeTheEnd() {
        TickleNotes notes = new TickleNotes();
        List<Integer> played = new ArrayList<>();
        for (double progress = 0; progress < 1; progress += 0.01) {
            played.addAll(notes.reached(progress));
        }
        assertThat(played).containsExactlyElementsOf(TickleNotes.TICKLE_KEYS);
        assertThat(played).isSorted();
        assertThat(notes.reached(1)).isEmpty();
    }

    @Test
    void aJumpOfTheGaugePlaysTheMissedNotesOnce() {
        TickleNotes notes = new TickleNotes();
        assertThat(notes.reached(0.1)).isEmpty();
        assertThat(notes.reached(0.5)).containsExactly(84, 88);
        assertThat(notes.reached(0.5)).isEmpty();
    }

    @Test
    void aNewTickleStartsTheArpeggioAgain() {
        TickleNotes notes = new TickleNotes();
        notes.reached(0.9);
        notes.reset();
        assertThat(notes.reached(0.25)).containsExactly(84);
    }

    @Test
    void softBrightInstrumentsAndHighKeys() {
        assertThat(TickleNotes.TICKLE_PROGRAM).isEqualTo(8);   // Celesta
        assertThat(TickleNotes.FANFARE_PROGRAM).isEqualTo(9);  // Glockenspiel
        assertThat(TickleNotes.FANFARE_KEYS).hasSize(4).isSorted();
        assertThat(TickleNotes.TICKLE_KEYS).allMatch(key -> key >= 72 && key <= 108);
    }
}
