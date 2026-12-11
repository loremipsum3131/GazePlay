package net.gazeplay.games.sprintfinish;

/**
 * Starting level (v1 {@code SprintFinishVariantGenerator}: {@code IntGameVariant} 1 to 17, labelled with the
 * number). Labels: {@code variant.<NAME>}.
 */
public enum SprintFinishVariant {
    LEVEL_1, LEVEL_2, LEVEL_3, LEVEL_4, LEVEL_5, LEVEL_6, LEVEL_7, LEVEL_8, LEVEL_9, LEVEL_10, LEVEL_11, LEVEL_12,
    LEVEL_13, LEVEL_14, LEVEL_15, LEVEL_16, LEVEL_17;

    /** v1 {@code getNumber()}. */
    public int level() {
        return Integer.parseInt(name().substring("LEVEL_".length()));
    }
}
