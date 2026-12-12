package net.gazeplay.games.math101;

/**
 * Numbers of the questions, from 0 to the maximum (v1 {@code Math101AllOperationsGameVariantGenerator}, same order). Labels:
 * {@code variant.<NAME>} ("From 0 to 8"), shared by the Math101 games.
 */
public enum AllOperationsVariant implements MathVariant {
    TO_5(5),
    TO_10(10),
    TO_15(15),
    TO_20(20);

    private final int max;

    AllOperationsVariant(int max) {
        this.max = max;
    }

    @Override
    public int max() {
        return max;
    }
}
