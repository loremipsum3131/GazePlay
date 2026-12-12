package net.gazeplay.games.pianosight.logic;

import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.assertj.core.api.Assertions.assertThat;

class PianoRulesTest {

    /** C D C C E: tiles 0, 1, 0, 0, 2 (the first one without the v1 mapping, the same for C). */
    private static PianoRules instructed() {
        PianoRules rules = new PianoRules(true);
        rules.load(Song.of(Songs.sequence(60, 62, 60, 60, 64)));
        return rules;
    }

    @Test
    void freePlayPlaysTheNoteOfEachTile() {
        PianoRules rules = new PianoRules(false);
        rules.load(Song.of(Songs.sequence(62)));
        assertThat(rules.fill(2)).isEqualTo(PianoRules.normal(2));
        assertThat(rules.enterTile(5)).isTrue();
        assertThat(rules.finishTile(5)).isEqualTo(OptionalInt.of(5 * 85 / 13 + 30));
        assertThat(rules.finishTile(0)).isEqualTo(OptionalInt.of(30));
        assertThat(rules.finishTile(13)).isEqualTo(OptionalInt.of(115));
        assertThat(rules.fills()).doesNotContain(PianoRules.LIT);
    }

    @Test
    void theTileOfTheFirstNoteIsLit() {
        PianoRules rules = instructed();
        assertThat(rules.expected()).isZero();
        assertThat(rules.fill(0)).isEqualTo(PianoRules.LIT);
        assertThat(rules.circleLit()).isFalse();
    }

    @Test
    void anotherTileLooksPressedUntilTheGazeLeaves() {
        PianoRules rules = instructed();
        assertThat(rules.enterTile(3)).isFalse();
        assertThat(rules.fill(3)).isEqualTo(PianoRules.pressed(3));
        rules.exitTile(3);
        assertThat(rules.fill(3)).isEqualTo(PianoRules.normal(3));
        assertThat(rules.fill(0)).isEqualTo(PianoRules.LIT);
    }

    @Test
    void playingTheLitTileLightsTheNextOne() {
        PianoRules rules = instructed();
        assertThat(rules.enterTile(0)).isTrue();
        assertThat(rules.finishTile(0)).isEqualTo(OptionalInt.of(60));
        assertThat(rules.expected()).isEqualTo(1);
        assertThat(rules.fill(0)).isEqualTo(PianoRules.pressed(0));
        assertThat(rules.fill(1)).isEqualTo(PianoRules.LIT);
        rules.exitTile(0);
        assertThat(rules.fill(0)).isEqualTo(PianoRules.normal(0));
    }

    @Test
    void theSameTileAgainLightsTheCircle() {
        PianoRules rules = instructed();
        rules.finishTile(0);
        rules.exitTile(0);
        assertThat(rules.finishTile(1)).isEqualTo(OptionalInt.of(62));
        rules.exitTile(1);
        assertThat(rules.finishTile(0)).isEqualTo(OptionalInt.of(60));
        // The next C is on the same tile: the circle lights, the tile looks pressed.
        assertThat(rules.circleLit()).isTrue();
        assertThat(rules.fill(0)).isEqualTo(PianoRules.pressed(0));
        assertThat(rules.enterCircle()).isTrue();
        PianoRules.CircleOutcome outcome = rules.finishCircle();
        assertThat(outcome).isEqualTo(new PianoRules.CircleOutcome(60, true));
        assertThat(rules.circleLit()).isFalse();
        assertThat(rules.fill(0)).isEqualTo(PianoRules.normal(0));
        assertThat(rules.fill(2)).isEqualTo(PianoRules.LIT);
        assertThat(rules.enterCircle()).isFalse();
    }

    @Test
    void theEndOfTheSongLightsNothing() {
        PianoRules rules = new PianoRules(true);
        rules.load(Song.of(Songs.sequence(64)));
        assertThat(rules.expected()).isEqualTo(4);
        assertThat(rules.finishTile(4)).isEqualTo(OptionalInt.of(64));
        assertThat(rules.expected()).isEqualTo(-1);
        assertThat(rules.fills()).doesNotContain(PianoRules.LIT);
        assertThat(rules.enterTile(4)).isFalse();
    }

    @Test
    void aFixationEndingOnATileNoLongerLitSkipsANoteAsV1() {
        PianoRules rules = instructed();
        rules.finishTile(0);
        // The gaze comes back on tile 0 (pressed, not lit) only once the next note is expected there.
        rules.exitTile(0);
        assertThat(rules.finishTile(1)).isPresent();
        assertThat(rules.finishTile(0)).isPresent();
        assertThat(rules.circleLit()).isTrue();
        // Tile 0 is expected but not lit (the circle is): its fixation consumes the note silently.
        assertThat(rules.enterTile(0)).isTrue();
        assertThat(rules.finishTile(0)).isEmpty();
        assertThat(rules.expected()).isEqualTo(2);
    }

    @Test
    void theFirstNoteUsesThePitchClassAsATileAsV1() {
        PianoRules rules = new PianoRules(true);
        // D sharp: pitch class 3, tile 3 for the first note (tile 8, hidden, for the following ones).
        rules.load(Song.of(Songs.sequence(63, 63)));
        assertThat(rules.fill(3)).isEqualTo(PianoRules.LIT);
        assertThat(rules.finishTile(3)).isEqualTo(OptionalInt.of(63));
        assertThat(rules.expected()).isEqualTo(8);
        assertThat(PianoRules.hidden(8)).isTrue();
        assertThat(rules.fill(8)).isEqualTo(PianoRules.LIT);
    }

    @Test
    void loadingASongStartsAgain() {
        PianoRules rules = instructed();
        rules.enterTile(4);
        rules.load(Song.of(Songs.sequence(65)));
        assertThat(rules.fill(4)).isEqualTo(PianoRules.normal(4));
        assertThat(rules.fill(0)).isEqualTo(PianoRules.normal(0));
        assertThat(rules.fill(5)).isEqualTo(PianoRules.LIT);
    }
}
