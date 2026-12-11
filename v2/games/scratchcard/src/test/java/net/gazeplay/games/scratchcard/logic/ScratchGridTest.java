package net.gazeplay.games.scratchcard.logic;

import net.gazeplay.games.scratchcard.logic.ScratchGrid.Cell;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ScratchGridTest {

    @Test
    void scratchingTheMiddleRemovesTheV1Trail() {
        ScratchGrid grid = new ScratchGrid(100, 100, 0.6f);

        var removed = grid.scratch(50, 50);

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
        ScratchGrid grid = new ScratchGrid(100, 100, 0.6f);
        grid.scratch(50, 50);

        assertThat(grid.scratch(50, 50)).isEmpty();
        assertThat(grid.remaining()).isEqualTo(10_000 - 315);
    }

    @Test
    void theTrailStopsAtTheEdges() {
        ScratchGrid grid = new ScratchGrid(100, 100, 0.6f);

        var removed = grid.scratch(0, 0);

        assertThat(removed).allSatisfy(cell -> {
            assertThat(cell.column()).isBetween(0, 9);
            assertThat(cell.line()).isBetween(0, 9);
        });
        assertThat(grid.remaining()).isEqualTo(10_000 - removed.size());
    }

    @Test
    void theRoundIsWonOnceAt60Percent() {
        // One line: a scratch at column c removes columns c - 10 to c + 9.
        ScratchGrid grid = new ScratchGrid(100, 1, 0.6f);
        grid.scratch(10, 0);
        grid.scratch(30, 0);
        grid.scratch(49, 0);
        assertThat(grid.remaining()).isEqualTo(41);
        assertThat(grid.checkWin()).isFalse();

        grid.scratch(50, 0);
        assertThat(grid.remaining()).isEqualTo(40);
        assertThat(grid.checkWin()).isTrue();
        assertThat(grid.finished()).isTrue();
        assertThat(grid.checkWin()).as("once per round").isFalse();
    }

    @Test
    void clearAllRemovesTheRestAndResetCoversAgain() {
        ScratchGrid grid = new ScratchGrid(100, 100, 0.6f);
        grid.scratch(50, 50);

        assertThat(grid.clearAll()).hasSize(10_000 - 315);
        assertThat(grid.remaining()).isZero();

        grid.reset();
        assertThat(grid.remaining()).isEqualTo(10_000);
        assertThat(grid.finished()).isFalse();
        assertThat(grid.isPresent(50, 50)).isTrue();
    }

    @Test
    void cellAtFindsTheTopmostRemainingBlock() {
        ScratchGrid grid = new ScratchGrid(100, 100, 0.6f);

        assertThat(grid.cellAt(25, 15, 10, 10)).contains(new Cell(2, 1));
        assertThat(grid.cellAt(-1, 15, 10, 10)).isEmpty();
        assertThat(grid.cellAt(1001.5, 15, 10, 10)).isEmpty();
        // The last block overflows by one pixel (width + 1).
        assertThat(grid.cellAt(1000.5, 15, 10, 10)).contains(new Cell(99, 1));
    }

    @Test
    void theOnePixelOverlapOfAPreviousBlockIsHitOnceTheNextOneIsGone() {
        ScratchGrid grid = new ScratchGrid(100, 1, 0.6f);
        grid.scratch(30, 0); // columns 20..39 removed

        // x = 400.5 is in column 40 (present).
        assertThat(grid.cellAt(400.5, 5, 10, 10)).contains(new Cell(40, 0));
        // x = 200.5 is in column 20 (removed), within the extra pixel of column 19 (present).
        assertThat(grid.cellAt(200.5, 5, 10, 10)).contains(new Cell(19, 0));
        // x = 205 is in column 20 only.
        assertThat(grid.cellAt(205, 5, 10, 10)).isEmpty();
    }
}
