package net.gazeplay.games.dice;

/**
 * Number of dice (v1 {@code DiceGameVariantGenerator}: {@code IntRangeVariantGenerator} from 1 to 6, labelled
 * with the number). Labels: {@code variant.<NAME>}.
 */
public enum DiceVariant {
    DICE_1(1),
    DICE_2(2),
    DICE_3(3),
    DICE_4(4),
    DICE_5(5),
    DICE_6(6);

    private final int count;

    DiceVariant(int count) {
        this.count = count;
    }

    /** Number of dice (v1 {@code getNumber()}). */
    public int count() {
        return count;
    }
}
