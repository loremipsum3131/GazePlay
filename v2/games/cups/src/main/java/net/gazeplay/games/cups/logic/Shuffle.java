package net.gazeplay.games.cups.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Plans the shuffle of a round (v1 {@code Strategy}), with the same random draws in the same order. The cups
 * stand on the middle row of a square grid of {@code cups} x {@code cups} cells; each exchange swaps two cups
 * through another row, so every cup ends on the middle row again.
 */
public final class Shuffle {

    /** v1 {@code CupsBallsGameLauncher}: three exchanges per round. */
    public static final int EXCHANGES = 3;

    private final int cells;
    private final int middle;
    private final RandomGenerator random;
    private final List<Move> moves = new ArrayList<>();

    private Shuffle(int cups, RandomGenerator random) {
        this.cells = cups;
        this.middle = cups / 2;
        this.random = random;
    }

    /**
     * The moves of {@code exchanges} exchanges between {@code cups} cups.
     *
     * @param random draws {@code nextInt(2)} (kind of exchange), then the cells, for each exchange (v1 order)
     */
    public static List<Move> plan(int cups, int exchanges, RandomGenerator random) {
        if (cups < 2) {
            throw new IllegalArgumentException("At least two cups: " + cups);
        }
        Shuffle shuffle = new Shuffle(cups, random);
        for (int exchange = 0; exchange < exchanges; exchange++) {
            // v1 enum Strategies: rotationUpDown, rotationMoveClosestInPlace.
            if (random.nextInt(2) == 0) {
                List<Integer> columns = shuffle.twoChoices(false);
                List<Integer> rows = shuffle.twoChoices(true);
                shuffle.rotationUpDown(columns.get(0), columns.get(1), rows.get(0), rows.get(1));
            } else {
                List<Integer> columns = shuffle.twoChoices(false);
                int row = shuffle.oneChoice();
                shuffle.rotationMoveClosestInPlace(columns.get(0), columns.get(1), row);
            }
        }
        return List.copyOf(shuffle.moves);
    }

    /** Both cups leave the middle row (on rows {@code firstRow} and {@code secondRow}) and swap columns. */
    private void rotationUpDown(int startColumn, int targetColumn, int firstRow, int secondRow) {
        moves.add(new Move(startColumn, middle, startColumn, firstRow));
        moves.add(new Move(startColumn, firstRow, targetColumn, firstRow));
        moves.add(new Move(targetColumn, middle, targetColumn, secondRow));
        moves.add(new Move(targetColumn, secondRow, startColumn, secondRow));
        moves.add(new Move(startColumn, secondRow, startColumn, middle));
        moves.add(new Move(targetColumn, firstRow, targetColumn, middle));
    }

    /**
     * One cup leaves the middle row and goes above (or below) the target column; the cups in between slide one
     * cell towards the freed place; then the cup comes down.
     */
    private void rotationMoveClosestInPlace(int startColumn, int targetColumn, int row) {
        moves.add(new Move(startColumn, middle, startColumn, row));
        moves.add(new Move(startColumn, row, targetColumn, row));
        if (Math.abs(startColumn - targetColumn) == 1) {
            moves.add(new Move(targetColumn, middle, startColumn, middle));
        } else if (startColumn < targetColumn) {
            for (int column = startColumn + 1; column <= targetColumn; column++) {
                moves.add(new Move(column, middle, column - 1, middle));
            }
        } else {
            for (int column = startColumn - 1; column >= targetColumn; column--) {
                moves.add(new Move(column, middle, column + 1, middle));
            }
        }
        moves.add(new Move(targetColumn, row, targetColumn, middle));
    }

    /** v1 {@code randomCupOneChoice(true)}: a row other than the middle one. */
    private int oneChoice() {
        List<Integer> candidates = candidates(true);
        return candidates.get(random.nextInt(candidates.size()));
    }

    /**
     * v1 {@code randomCupTwoChoices}: two different cells. For rows, v1 then removes some candidates <em>by
     * value</em> ({@code List.remove(Integer)}), comparing values with the <em>index</em> drawn; this quirk is
     * kept so that the shuffles are those of v1.
     */
    private List<Integer> twoChoices(boolean rows) {
        List<Integer> candidates = candidates(rows);
        List<Integer> choices = new ArrayList<>(2);
        for (int draw = 0; draw < 2; draw++) {
            int index = random.nextInt(candidates.size());
            choices.add(candidates.remove(/* index */ index));
            if (rows) {
                if (index < middle) {
                    for (int value = 0; value < index; value++) {
                        candidates.remove(Integer.valueOf(value));
                    }
                } else {
                    for (int value = index; value < cells; value++) {
                        candidates.remove(Integer.valueOf(value));
                    }
                }
            }
        }
        return choices;
    }

    private List<Integer> candidates(boolean rows) {
        List<Integer> candidates = new ArrayList<>(cells);
        for (int cell = 0; cell < cells; cell++) {
            if (!rows || cell != middle) {
                candidates.add(cell);
            }
        }
        return candidates;
    }
}
