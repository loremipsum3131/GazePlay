package net.gazeplay.games.cups.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShuffleTest {

    @Test
    void rotationUpDownWithThreeCups() {
        // Exchange kind 0; columns: index 0 of [0,1,2], index 0 of [1,2]; rows: index 0 of [0,2], index 0 of [2].
        ScriptedRandom random = new ScriptedRandom(0, 0, 0, 0, 0);
        assertThat(Shuffle.plan(3, 1, random)).containsExactly(
            new Move(0, 1, 0, 0),
            new Move(0, 0, 1, 0),
            new Move(1, 1, 1, 2),
            new Move(1, 2, 0, 2),
            new Move(0, 2, 0, 1),
            new Move(1, 0, 1, 1));
        assertThat(random.exhausted()).isTrue();
    }

    @Test
    void rowsAreRemovedByValueAsInV1() {
        // Five cups, rows [0,1,3,4]: index 1 (row 1) is drawn, then v1 removes the *value* 0 (values below the
        // index 1): [3,4], so the second row is 3.
        ScriptedRandom random = new ScriptedRandom(0, 0, 0, 1, 0);
        assertThat(Shuffle.plan(5, 1, random)).containsExactly(
            new Move(0, 2, 0, 1),
            new Move(0, 1, 1, 1),
            new Move(1, 2, 1, 3),
            new Move(1, 3, 0, 3),
            new Move(0, 3, 0, 2),
            new Move(1, 1, 1, 2));
        assertThat(random.exhausted()).isTrue();
    }

    @Test
    void rowsAboveTheIndexAreRemovedByValue() {
        // Rows [0,1,3,4]: index 2 (row 3) is drawn, [0,1,4] remains, then v1 removes the values 2 to 4: [0,1].
        // Second draw: bound 2, index 1 is row 1.
        ScriptedRandom random = new ScriptedRandom(0, 4, 0, 2, 1);
        assertThat(Shuffle.plan(5, 1, random)).startsWith(new Move(4, 2, 4, 3), new Move(4, 3, 0, 3),
            new Move(0, 2, 0, 1));
        assertThat(random.exhausted()).isTrue();
    }

    @Test
    void moveClosestInPlaceWithNeighbours() {
        // Exchange kind 1; columns 2 then 1 (index 1 of [0,1]); row index 1 of [0,2]: row 2.
        ScriptedRandom random = new ScriptedRandom(1, 2, 1, 1);
        assertThat(Shuffle.plan(3, 1, random)).containsExactly(
            new Move(2, 1, 2, 2),
            new Move(2, 2, 1, 2),
            new Move(1, 1, 2, 1),
            new Move(1, 2, 1, 1));
        assertThat(random.exhausted()).isTrue();
    }

    @Test
    void moveClosestInPlaceSlidesTheCupsInBetween() {
        // Five cups: column 0 to column 3 by row 4 (index 3 of [0,1,3,4]); cups 1, 2, 3 slide left.
        ScriptedRandom random = new ScriptedRandom(1, 0, 2, 3);
        assertThat(Shuffle.plan(5, 1, random)).containsExactly(
            new Move(0, 2, 0, 4),
            new Move(0, 4, 3, 4),
            new Move(1, 2, 0, 2),
            new Move(2, 2, 1, 2),
            new Move(3, 2, 2, 2),
            new Move(3, 4, 3, 2));

        ScriptedRandom backwards = new ScriptedRandom(1, 4, 0, 0);
        assertThat(Shuffle.plan(5, 1, backwards)).containsExactly(
            new Move(4, 2, 4, 0),
            new Move(4, 0, 0, 0),
            new Move(3, 2, 4, 2),
            new Move(2, 2, 3, 2),
            new Move(1, 2, 2, 2),
            new Move(0, 2, 1, 2),
            new Move(0, 0, 0, 2));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5})
    void everyShuffleIsPlayableAndEndsOnTheMiddleRow(int cups) {
        SplittableRandom seeds = new SplittableRandom(7);
        for (int run = 0; run < 2000; run++) {
            List<Move> moves = Shuffle.plan(cups, Shuffle.EXCHANGES, seeds.split());
            assertThat(moves).hasSizeGreaterThanOrEqualTo(Shuffle.EXCHANGES * 4);
            CupGrid grid = new CupGrid(cups);
            for (Move move : moves) {
                assertThat(grid.cupAt(move.toX(), move.toY())).as("target of %s is free", move).isEqualTo(-1);
                grid.apply(move);
            }
            Set<Integer> columns = new HashSet<>();
            for (int cup = 0; cup < cups; cup++) {
                assertThat(grid.row(cup)).isEqualTo(cups / 2);
                columns.add(grid.column(cup));
            }
            assertThat(columns).hasSize(cups);
        }
    }

    @Test
    void aMoveFromAnEmptyCellFails() {
        CupGrid grid = new CupGrid(3);
        assertThatThrownBy(() -> grid.apply(new Move(0, 0, 1, 0))).isInstanceOf(IllegalStateException.class);
        assertThat(grid.apply(new Move(2, 1, 2, 0))).isEqualTo(2);
        assertThat(grid.cupAt(2, 0)).isEqualTo(2);
        assertThat(grid.cupAt(2, 1)).isEqualTo(-1);
    }

    @Test
    void atLeastTwoCups() {
        assertThatThrownBy(() -> Shuffle.plan(1, 1, new ScriptedRandom())).isInstanceOf(IllegalArgumentException.class);
    }
}
