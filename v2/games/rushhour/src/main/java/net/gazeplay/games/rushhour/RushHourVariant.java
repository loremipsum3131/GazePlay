package net.gazeplay.games.rushhour;

/**
 * Starting level (v1 {@code RushHourGameVariant}: {@code IntGameVariant} 1 to 33, labelled with the number). After
 * each win the next level follows, back to level 1 after 33. Labels: {@code variant.<NAME>}.
 */
public enum RushHourVariant {
    LEVEL_1, LEVEL_2, LEVEL_3, LEVEL_4, LEVEL_5, LEVEL_6, LEVEL_7, LEVEL_8, LEVEL_9, LEVEL_10, LEVEL_11,
    LEVEL_12, LEVEL_13, LEVEL_14, LEVEL_15, LEVEL_16, LEVEL_17, LEVEL_18, LEVEL_19, LEVEL_20, LEVEL_21, LEVEL_22,
    LEVEL_23, LEVEL_24, LEVEL_25, LEVEL_26, LEVEL_27, LEVEL_28, LEVEL_29, LEVEL_30, LEVEL_31, LEVEL_32, LEVEL_33;

    /** Level number, from 1 (v1 {@code getNumber()}). */
    public int number() {
        return Integer.parseInt(name().substring("LEVEL_".length()));
    }
}
