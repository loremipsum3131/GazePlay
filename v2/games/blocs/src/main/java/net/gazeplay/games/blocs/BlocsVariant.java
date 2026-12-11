package net.gazeplay.games.blocs;

/**
 * Size of the Blocks grid (v1 {@code SquareDimensionVariantGenerator(2, 9)}: {@code DimensionGameVariant(n, n)},
 * labelled {@code "<n>x<n>"}, same order). Labels: {@code variant.<NAME>}.
 */
public enum BlocsVariant {
    SIZE_2X2(2),
    SIZE_3X3(3),
    SIZE_4X4(4),
    SIZE_5X5(5),
    SIZE_6X6(6),
    SIZE_7X7(7),
    SIZE_8X8(8),
    SIZE_9X9(9);

    private final int size;

    BlocsVariant(int size) {
        this.size = size;
    }

    /** Number of lines and of columns. */
    public int size() {
        return size;
    }
}
