package net.gazeplay.games.connect4.logic;

import org.junit.jupiter.api.Test;

import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class Connect4LogicTest {

    @Test
    void tokensPileUpFromTheBottom() {
        Connect4Grid grid = new Connect4Grid();
        assertThat(grid.drop(2, Connect4Grid.PLAYER)).isEqualTo(5);
        assertThat(grid.drop(2, Connect4Grid.COMPUTER)).isEqualTo(4);
        assertThat(grid.cell(2, 5)).isEqualTo(Connect4Grid.PLAYER);
        assertThat(grid.cell(2, 4)).isEqualTo(Connect4Grid.COMPUTER);
        for (int i = 0; i < 4; i++) {
            grid.drop(2, Connect4Grid.PLAYER);
        }
        assertThat(grid.drop(2, Connect4Grid.PLAYER)).isEqualTo(-1);
        assertThat(grid.possiblePlays()).containsExactly(0, 1, 3, 4, 5, 6);
    }

    @Test
    void fourInARowWinInEveryDirection() {
        Connect4Grid horizontal = new Connect4Grid();
        for (int column = 1; column <= 4; column++) {
            assertThat(horizontal.winner()).isZero();
            horizontal.drop(column, Connect4Grid.COMPUTER);
        }
        assertThat(horizontal.winner()).isEqualTo(Connect4Grid.COMPUTER);

        Connect4Grid vertical = new Connect4Grid();
        for (int i = 0; i < 4; i++) {
            assertThat(vertical.winner()).isZero();
            vertical.drop(6, Connect4Grid.PLAYER);
        }
        assertThat(vertical.winner()).isEqualTo(Connect4Grid.PLAYER);

        Connect4Grid diagonal = new Connect4Grid();
        for (int column = 0; column < 4; column++) {
            for (int below = 0; below < column; below++) {
                diagonal.drop(column, Connect4Grid.COMPUTER);
            }
            diagonal.drop(column, Connect4Grid.PLAYER);
        }
        assertThat(diagonal.winner()).isEqualTo(Connect4Grid.PLAYER);

        Connect4Grid antiDiagonal = new Connect4Grid();
        for (int column = 0; column < 4; column++) {
            for (int below = 0; below < 3 - column; below++) {
                antiDiagonal.drop(column, Connect4Grid.PLAYER);
            }
            antiDiagonal.drop(column, Connect4Grid.COMPUTER);
        }
        assertThat(antiDiagonal.winner()).isEqualTo(Connect4Grid.COMPUTER);
    }

    @Test
    void threeInARowAreNotEnough() {
        Connect4Grid grid = new Connect4Grid();
        grid.drop(0, Connect4Grid.PLAYER);
        grid.drop(1, Connect4Grid.PLAYER);
        grid.drop(2, Connect4Grid.PLAYER);
        grid.drop(3, Connect4Grid.COMPUTER);
        grid.drop(4, Connect4Grid.PLAYER);
        assertThat(grid.winner()).isZero();
    }

    @Test
    void theComputerPlaysAColumnThatIsNotFull() {
        Connect4Grid grid = new Connect4Grid();
        for (int column = 0; column < Connect4Grid.COLUMNS; column++) {
            if (column != 4) {
                for (int row = 0; row < Connect4Grid.ROWS; row++) {
                    grid.drop(column, (row + column / 2) % 2 + 1);
                }
            }
        }
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (int i = 0; i < 20; i++) {
            assertThat(grid.computerPlay(random)).isEqualTo(4);
        }
        for (int row = 0; row < Connect4Grid.ROWS; row++) {
            grid.drop(4, Connect4Grid.PLAYER);
        }
        assertThat(grid.computerPlay(random)).isEqualTo(-1);
        grid.clear();
        assertThat(grid.possiblePlays()).hasSize(Connect4Grid.COLUMNS);
        assertThat(grid.cell(4, 5)).isZero();
    }

    @Test
    void v1Layout() {
        Connect4Layout wide = new Connect4Layout(1920, 1080);
        assertThat(wide.cellSize()).isCloseTo(153, within(1e-9));
        assertThat(wide.gridWidth()).isCloseTo(1071, within(1e-9));
        assertThat(wide.gridX()).isCloseTo(424.5, within(1e-9));
        assertThat(wide.gridY()).isCloseTo(162, within(1e-9));
        Connect4Layout narrow = new Connect4Layout(700, 1000);
        assertThat(narrow.cellSize()).isCloseTo(80, within(1e-9));
        assertThat(Connect4Layout.fallMillis(5)).isCloseTo(300, within(1e-9));
        assertThat(Connect4Layout.fallMillis(0)).isCloseTo(50, within(1e-9));
    }
}
