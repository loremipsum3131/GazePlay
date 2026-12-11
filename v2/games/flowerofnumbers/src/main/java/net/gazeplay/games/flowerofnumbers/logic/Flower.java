package net.gazeplay.games.flowerofnumbers.logic;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * The rules of v1 {@code Flower}: the pistil shows a number from 1 to {@value #NUMBER_LIMIT}; each petal holds up
 * to {@link Petal#capacity()} number objects. A petal is complete when the values it holds add up to the pistil
 * (more or fewer objects than needed are allowed), the flower when all its petals are. An empty cell holds 0.
 */
public final class Flower {

    /** Largest value of the pistil (and of the number words). */
    public static final int NUMBER_LIMIT = 20;

    private final Map<Petal, int[]> cells = new EnumMap<>(Petal.class);
    private int pistil;
    private boolean winClaimed;

    public Flower() {
        for (Petal petal : Petal.values()) {
            cells.put(petal, new int[petal.capacity()]);
        }
    }

    /** Empties every petal and resets the pistil to 0 (v1 {@code init}), for a new round. */
    public void init() {
        pistil = 0;
        winClaimed = false;
        for (int[] petal : cells.values()) {
            Arrays.fill(petal, 0);
        }
    }

    /** Number to make on each petal. */
    public int pistil() {
        return pistil;
    }

    public void setPistil(int value) {
        pistil = value;
    }

    /** Value held in {@code petal} at {@code index} (0: empty). */
    public int get(Petal petal, int index) {
        return cells.get(petal)[index];
    }

    /**
     * Puts {@code value} in the first empty cell of {@code petal} and returns that cell's index.
     *
     * @throws IllegalStateException if the petal is full
     * @throws IllegalArgumentException if {@code value} is not positive
     */
    public int add(Petal petal, int value) {
        if (value <= 0) {
            throw new IllegalArgumentException("Value must be positive: " + value);
        }
        int index = firstEmptyCell(petal);
        if (index < 0) {
            throw new IllegalStateException(petal + " petal is full");
        }
        cells.get(petal)[index] = value;
        return index;
    }

    /** Empties the cell {@code index} of {@code petal}. */
    public void remove(Petal petal, int index) {
        cells.get(petal)[index] = 0;
    }

    /** Index of the first empty cell of {@code petal}, or -1 when it is full. */
    public int firstEmptyCell(Petal petal) {
        int[] values = cells.get(petal);
        for (int index = 0; index < values.length; index++) {
            if (values[index] == 0) {
                return index;
            }
        }
        return -1;
    }

    /** Whether every cell of {@code petal} holds an object: its objects can no longer be chosen. */
    public boolean petalIsFull(Petal petal) {
        return firstEmptyCell(petal) < 0;
    }

    /** Whether the values held by {@code petal} add up to the pistil (its aura shows). */
    public boolean petalIsComplete(Petal petal) {
        return Arrays.stream(cells.get(petal)).sum() == pistil;
    }

    /** Whether every petal is complete: the round is won. */
    public boolean isComplete() {
        for (Petal petal : Petal.values()) {
            if (!petalIsComplete(petal)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether the win of this round should be counted now: {@code true} the first time it is called on a complete
     * flower in a round, {@code false} afterwards (v1 counted a second goal when two objects still flying when the
     * flower became complete both landed).
     */
    public boolean claimWin() {
        if (winClaimed || !isComplete()) {
            return false;
        }
        winClaimed = true;
        return true;
    }
}
