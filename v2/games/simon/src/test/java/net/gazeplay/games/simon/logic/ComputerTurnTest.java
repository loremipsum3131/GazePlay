package net.gazeplay.games.simon.logic;

import net.gazeplay.games.simon.logic.ComputerTurn.Kind;
import net.gazeplay.games.simon.logic.ComputerTurn.Step;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ComputerTurnTest {

    @Test
    void oneNoteAfterThreeSecondsLitTwoSecondsThenThePlayerOneSecondLater() {
        assertThat(ComputerTurn.plan(1)).containsExactly(
            new Step(Duration.ofSeconds(3), Kind.NOTE_ON, 0),
            new Step(Duration.ofSeconds(5), Kind.NOTE_OFF, 0),
            new Step(Duration.ofSeconds(6), Kind.PLAYER_TURN, -1));
    }

    @Test
    void aNoteEveryThreeSeconds() {
        assertThat(ComputerTurn.plan(3)).containsExactly(
            new Step(Duration.ofSeconds(3), Kind.NOTE_ON, 0),
            new Step(Duration.ofSeconds(5), Kind.NOTE_OFF, 0),
            new Step(Duration.ofSeconds(6), Kind.NOTE_ON, 1),
            new Step(Duration.ofSeconds(8), Kind.NOTE_OFF, 1),
            new Step(Duration.ofSeconds(9), Kind.NOTE_ON, 2),
            new Step(Duration.ofSeconds(11), Kind.NOTE_OFF, 2),
            new Step(Duration.ofSeconds(12), Kind.PLAYER_TURN, -1));
    }

    @Test
    void anEmptySequenceHandsOverAtOnce() {
        assertThat(ComputerTurn.plan(0)).containsExactly(new Step(Duration.ZERO, Kind.PLAYER_TURN, -1));
    }

    @Test
    void stepsAreInTimeOrderAndThePlayerComesLast() {
        List<Step> steps = ComputerTurn.plan(33);
        assertThat(steps).hasSize(67);
        for (int i = 1; i < steps.size(); i++) {
            assertThat(steps.get(i).at()).isGreaterThan(steps.get(i - 1).at());
        }
        assertThat(steps.getLast()).isEqualTo(new Step(Duration.ofSeconds(3 + 3 * 33), Kind.PLAYER_TURN, -1));
    }

    @Test
    void rejectsANegativeCount() {
        assertThatThrownBy(() -> ComputerTurn.plan(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void notesAreFourDifferentNotesOfTheSeven() {
        Map<String, Integer> seen = new HashMap<>();
        Random random = new Random(3);
        for (int game = 0; game < 200; game++) {
            Map<Pad, String> notes = Notes.draw(random);
            assertThat(notes).containsOnlyKeys(Pad.values());
            assertThat(notes.values()).doesNotHaveDuplicates().allMatch(Notes.ALL::contains);
            notes.values().forEach(note -> seen.merge(note, 1, Integer::sum));
        }
        assertThat(seen).containsOnlyKeys(Notes.ALL);
    }
}
