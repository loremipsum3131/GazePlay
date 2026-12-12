package net.gazeplay.games.math101;

/**
 * Numbers of the questions, from 0 to the maximum (v1 {@code Math101MultiplicationGameVariantGenerator}, same order). Labels:
 * {@code variant.<NAME>} ("From 0 to 8"), shared by the Math101 games.
 */
public enum MultiplicationVariant implements MathVariant {
    TO_3(3),
    TO_5(5),
    TO_7(7),
    TO_9(9),
    TO_11(11),
    TO_12(12);

    private final int max;

    MultiplicationVariant(int max) {
        this.max = max;
    }

    @Override
    public int max() {
        return max;
    }
}
