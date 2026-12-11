package net.gazeplay.games.blocs.logic;

import net.gazeplay.games.blocs.logic.BlocGrid.Cell;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BlocGridTest {

    /** ScratchCard rules on a single line. */
    private static final BlocsRules SCRATCH_LINE = new BlocsRules(100, 1, false, 0.6f, true);

    @Test
    void blocksRulesAreThoseOfTheV1Launchers() {
        assertThat(BlocsRules.blocks(4)).isEqualTo(new BlocsRules(4, 4, true, 1f, false));
        assertThat(BlocsRules.SCRATCH_CARD).isEqualTo(new BlocsRules(100, 100, false, 0.6f, true));
    }

    @Test
    void withoutTrailLookingRemovesOnlyTheBlockLookedAt() {
        BlocGrid grid = new BlocGrid(BlocsRules.blocks(3));

        assertThat(grid.look(1, 2)).containsExactly(new Cell(1, 2));
        assertThat(grid.remaining()).isEqualTo(8);
        assertThat(grid.look(1, 2)).as("already gone").isEmpty();
        assertThat(grid.remaining()).isEqualTo(8);
    }

    @Test
    void blocksIsWonOnlyOnceEveryBlockIsGone() {
        BlocGrid grid = new BlocGrid(BlocsRules.blocks(2));
        grid.look(0, 0);
        grid.look(0, 1);
        grid.look(1, 0);
        assertThat(grid.checkWin()).isFalse();

        grid.look(1, 1);
        assertThat(grid.remaining()).isZero();
        assertThat(grid.checkWin()).isTrue();
        assertThat(grid.checkWin()).as("once per round").isFalse();
        assertThat(grid.clearAll()).isEmpty();
    }

    @Test
    void anEmptyGridIsRejected() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new BlocsRules(0, 3, true, 1, false))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void scratchingTheMiddleRemovesTheV1Trail() {
        BlocGrid grid = new BlocGrid(BlocsRules.SCRATCH_CARD);

        var removed = grid.look(50, 50);

        // The 317 integer points of the closed disc of radius 10, minus (10, 0) and (0, 10): offsets stop at 9.
        assertThat(removed).hasSize(315).contains(new Cell(50, 50), new Cell(40, 50), new Cell(50, 40),
            new Cell(59, 50), new Cell(50, 59));
        assertThat(removed).doesNotContain(new Cell(60, 50), new Cell(50, 60), new Cell(41, 41));
        assertThat(grid.remaining()).isEqualTo(10_000 - 315);
        assertThat(grid.isPresent(50, 50)).isFalse();
        assertThat(grid.isPresent(60, 50)).isTrue();
    }

    @Test
    void scratchingTwiceTheSamePlaceRemovesNothingMore() {
        BlocGrid grid = new BlocGrid(BlocsRules.SCRATCH_CARD);
        grid.look(50, 50);

        assertThat(grid.look(50, 50)).isEmpty();
        assertThat(grid.remaining()).isEqualTo(10_000 - 315);
    }

    @Test
    void theTrailStopsAtTheEdges() {
        BlocGrid grid = new BlocGrid(BlocsRules.SCRATCH_CARD);

        var removed = grid.look(0, 0);

        assertThat(removed).allSatisfy(cell -> {
            assertThat(cell.column()).isBetween(0, 9);
            assertThat(cell.line()).isBetween(0, 9);
        });
        assertThat(grid.remaining()).isEqualTo(10_000 - removed.size());
    }

    @Test
    void theRoundIsWonOnceAt60Percent() {
        // One line: a scratch at column c removes columns c - 10 to c + 9.
        BlocGrid grid = new BlocGrid(SCRATCH_LINE);
        grid.look(10, 0);
        grid.look(30, 0);
        grid.look(49, 0);
        assertThat(grid.remaining()).isEqualTo(41);
        assertThat(grid.checkWin()).isFalse();

        grid.look(50, 0);
        assertThat(grid.remaining()).isEqualTo(40);
        assertThat(grid.checkWin()).isTrue();
        assertThat(grid.finished()).isTrue();
        assertThat(grid.checkWin()).as("once per round").isFalse();
    }

    @Test
    void clearAllRemovesTheRestAndResetCoversAgain() {
        BlocGrid grid = new BlocGrid(BlocsRules.SCRATCH_CARD);
        grid.look(50, 50);

        assertThat(grid.clearAll()).hasSize(10_000 - 315);
        assertThat(grid.remaining()).isZero();

        grid.reset();
        assertThat(grid.remaining()).isEqualTo(10_000);
        assertThat(grid.finished()).isFalse();
        assertThat(grid.isPresent(50, 50)).isTrue();
    }

    @Test
    void cellAtFindsTheTopmostRemainingBlock() {
        BlocGrid grid = new BlocGrid(BlocsRules.SCRATCH_CARD);

        assertThat(grid.cellAt(25, 15, 10, 10)).contains(new Cell(2, 1));
        assertThat(grid.cellAt(-1, 15, 10, 10)).isEmpty();
        assertThat(grid.cellAt(1001.5, 15, 10, 10)).isEmpty();
        // The last block overflows by one pixel (width + 1).
        assertThat(grid.cellAt(1000.5, 15, 10, 10)).contains(new Cell(99, 1));
    }

    @Test
    void theOnePixelOverlapOfAPreviousBlockIsHitOnceTheNextOneIsGone() {
        BlocGrid grid = new BlocGrid(SCRATCH_LINE);
        grid.look(30, 0); // columns 20..39 removed

        // x = 400.5 is in column 40 (present).
        assertThat(grid.cellAt(400.5, 5, 10, 10)).contains(new Cell(40, 0));
        // x = 200.5 is in column 20 (removed), within the extra pixel of column 19 (present).
        assertThat(grid.cellAt(200.5, 5, 10, 10)).contains(new Cell(19, 0));
        // x = 205 is in column 20 only.
        assertThat(grid.cellAt(205, 5, 10, 10)).isEmpty();
    }
}
