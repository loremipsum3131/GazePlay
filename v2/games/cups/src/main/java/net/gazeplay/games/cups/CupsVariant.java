package net.gazeplay.games.cups;

/**
 * Number of cups (v1 {@code CupsBallsGameVariantGenerator}: {@code IntListVariantGenerator} 3 and 5, labelled
 * with the number). Labels: {@code variant.<NAME>}.
 */
public enum CupsVariant {
    CUPS_3(3),
    CUPS_5(5);

    private final int cups;

    CupsVariant(int cups) {
        this.cups = cups;
    }

    /** Number of cups (v1 {@code getNumber()}). */
    public int cups() {
        return cups;
    }
}
