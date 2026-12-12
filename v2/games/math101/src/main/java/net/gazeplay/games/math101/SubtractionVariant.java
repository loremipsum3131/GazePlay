package net.gazeplay.games.math101;

/**
 * Numbers of the questions, from 0 to the maximum (v1 {@code Math101SubstractionGameVariantGenerator}, same order). Labels:
 * {@code variant.<NAME>} ("From 0 to 8"), shared by the Math101 games.
 */
public enum SubtractionVariant implements MathVariant {
    TO_8(8),
    TO_12(12),
    TO_20(20);

    private final int max;

    SubtractionVariant(int max) {
        this.max = max;
    }

    @Override
    public int max() {
        return max;
    }
}
