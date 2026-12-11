package net.gazeplay.games.flowerofnumbers.logic;

import java.util.Locale;

/**
 * The five petals of the flower (v1 {@code Petal}), in the v1 order, which is also the order of their number
 * objects on screen.
 */
public enum Petal {
    DIGITS(9, 4),
    WORDS(20, 1),
    FINGERS(5, 4),
    DICE(6, 4),
    MONEY(4, 4);

    private final int numberOfObjects;
    private final int capacity;

    Petal(int numberOfObjects, int capacity) {
        this.numberOfObjects = numberOfObjects;
        this.capacity = capacity;
    }

    /** How many number objects are offered for this petal. */
    public int numberOfObjects() {
        return numberOfObjects;
    }

    /** How many number objects the petal can hold. */
    public int capacity() {
        return capacity;
    }

    /** Lower-case name, as in the v1 resource names ({@code auras/digits.png}). */
    public String resourceName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
