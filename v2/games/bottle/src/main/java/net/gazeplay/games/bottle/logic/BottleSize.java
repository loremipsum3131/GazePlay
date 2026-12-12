package net.gazeplay.games.bottle.logic;

/**
 * Size of the bottles (v1 {@code createBottle}): a bottle is {@code width / widthDivisor} wide and
 * {@code height / heightDivisor} high. The "Infinity" bottles have the normal size.
 */
public enum BottleSize {
    TINY(24, 12),
    SMALL(16, 8),
    NORMAL(12, 6),
    HIGH(12, 4),
    BIG(8, 4);

    private final int widthDivisor;
    private final int heightDivisor;

    BottleSize(int widthDivisor, int heightDivisor) {
        this.widthDivisor = widthDivisor;
        this.heightDivisor = heightDivisor;
    }

    /** v1 {@code sizex}. */
    public int widthDivisor() {
        return widthDivisor;
    }

    /** v1 {@code sizey}. */
    public int heightDivisor() {
        return heightDivisor;
    }
}
