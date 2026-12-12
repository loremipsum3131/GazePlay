package net.gazeplay.games.order;

/**
 * Number of targets (v1 {@code OrdersGameVariantGenerator}: {@code IntListVariantGenerator} 3, 5 and 7, labelled
 * with the number). Labels: {@code variant.<NAME>}.
 */
public enum OrderVariant {
    TARGETS_3(3),
    TARGETS_5(5),
    TARGETS_7(7);

    private final int targets;

    OrderVariant(int targets) {
        this.targets = targets;
    }

    /** Number of targets (v1 {@code getNumber()}). */
    public int targets() {
        return targets;
    }
}
