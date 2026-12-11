package net.gazeplay.games.literacy.logic;

import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * One round of Letters (v1 {@code Letters.createCards} and {@code Bloc.onCorrectBlocSelected}): a grid of letters
 * where the asked letter fills about 60 % of the cells (at least one). Each cell showing the asked letter must be
 * selected; selecting the last one wins the round. Selecting another letter changes nothing to the round.
 */
public final class LettersRound {

    /** v1 alphabet: the 26 Latin letters, lower case, whatever the language. */
    public static final List<String> ALPHABET = List.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l",
        "m", "n", "o", "p", "q", "r", "s", "t", "u", "v", "w", "x", "y", "z");

    /** What a selection does. */
    public enum Outcome {
        /** Another letter: nothing changes (v1 {@code onWrongBlocSelected}, a visual cue only). */
        WRONG,
        /** The asked letter, but others remain: the cell is removed. */
        CORRECT,
        /** The last cell showing the asked letter: every cell is removed and the round is won. */
        WON,
        /** The cell was already removed, or the round is over: ignored. */
        IGNORED
    }

    private final String mainLetter;
    private final String[][] letters;
    private final boolean[][] removed;
    private int remaining;

    private LettersRound(String mainLetter, String[][] letters) {
        this.mainLetter = mainLetter;
        this.letters = letters;
        this.removed = new boolean[letters.length][letters[0].length];
        int count = 0;
        for (String[] line : letters) {
            for (String letter : line) {
                if (letter.equals(mainLetter)) {
                    count++;
                }
            }
        }
        this.remaining = count;
    }

    /** v1 {@code pickRandomLetter}: one of the 26 letters. */
    public static String pickLetter(RandomGenerator random) {
        return ALPHABET.get(random.nextInt(ALPHABET.size()));
    }

    /**
     * v1 {@code createCards}, with the same draws in the same order: a cell that surely shows {@code mainLetter},
     * then for each cell (line by line) a float; below {@code 0.6 - 1 / cells} the cell shows {@code mainLetter},
     * otherwise a random letter (which may be {@code mainLetter} too).
     */
    public static LettersRound generate(int lines, int columns, String mainLetter, RandomGenerator random) {
        if (lines <= 0 || columns <= 0) {
            throw new IllegalArgumentException("Empty grid: " + lines + " x " + columns);
        }
        Objects.requireNonNull(mainLetter, "mainLetter");
        int lineTrue = random.nextInt(lines);
        int columnTrue = random.nextInt(columns);
        double threshold = 0.6d - (1d / (columns * lines));
        String[][] letters = new String[lines][columns];
        for (int i = 0; i < lines; i++) {
            for (int j = 0; j < columns; j++) {
                float f = random.nextFloat();
                if (i == lineTrue && j == columnTrue) {
                    letters[i][j] = mainLetter;
                } else if (f < threshold) {
                    letters[i][j] = mainLetter;
                } else {
                    letters[i][j] = pickLetter(random);
                }
            }
        }
        return new LettersRound(mainLetter, letters);
    }

    /** A round with the given letters ({@code letters[line][column]}), for tests. */
    public static LettersRound of(String mainLetter, String[][] letters) {
        if (letters.length == 0 || letters[0].length == 0) {
            throw new IllegalArgumentException("Empty grid");
        }
        String[][] copy = new String[letters.length][];
        for (int i = 0; i < letters.length; i++) {
            copy[i] = letters[i].clone();
        }
        return new LettersRound(Objects.requireNonNull(mainLetter, "mainLetter"), copy);
    }

    /** The asked letter, lower case. */
    public String mainLetter() {
        return mainLetter;
    }

    public int lines() {
        return letters.length;
    }

    public int columns() {
        return letters[0].length;
    }

    /** Letter of a cell, lower case. */
    public String letterAt(int line, int column) {
        return letters[line][column];
    }

    /** Whether the cell shows the asked letter. */
    public boolean isMain(int line, int column) {
        return letters[line][column].equals(mainLetter);
    }

    /** Cells showing the asked letter still to select. */
    public int remaining() {
        return remaining;
    }

    public boolean won() {
        return remaining == 0;
    }

    /** Whether the cell has been removed (selected with the asked letter, or cleared by the win). */
    public boolean isRemoved(int line, int column) {
        return removed[line][column];
    }

    /** A completed fixation on a cell. */
    public Outcome select(int line, int column) {
        if (won() || removed[line][column]) {
            return Outcome.IGNORED;
        }
        if (!isMain(line, column)) {
            return Outcome.WRONG;
        }
        removed[line][column] = true;
        remaining--;
        if (remaining == 0) {
            for (boolean[] cells : removed) {
                java.util.Arrays.fill(cells, true);
            }
            return Outcome.WON;
        }
        return Outcome.CORRECT;
    }
}
