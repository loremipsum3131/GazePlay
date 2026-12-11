package net.gazeplay.games.egg;

import net.gazeplay.sdk.GroupedVariant;

/**
 * Number of fixations before the egg hatches, and whether the shell shrinks at each step (v1
 * {@code EggGameVariantGenerator}: {@code IntStringGameVariant(steps, "Classic" | "ImageShrink")}, same order).
 * Labels: {@code variant.<NAME>}.
 */
public enum EggVariant implements GroupedVariant {
    CLASSIC_2(2, false),
    CLASSIC_3(3, false),
    CLASSIC_4(4, false),
    CLASSIC_5(5, false),
    IMAGE_SHRINK_2(2, true),
    IMAGE_SHRINK_3(3, true),
    IMAGE_SHRINK_4(4, true),
    IMAGE_SHRINK_5(5, true);

    private final int steps;
    private final boolean shrink;

    EggVariant(int steps, boolean shrink) {
        this.steps = steps;
        this.shrink = shrink;
    }

    /** Fixations needed to hatch the egg (v1 {@code getNumber()}). */
    public int steps() {
        return steps;
    }

    /** Whether the shell shrinks at each step (v1 {@code "ImageShrink"}). */
    public boolean shrink() {
        return shrink;
    }

    /** v1 tabs of the variant dialog: Classic, ImageShrink. */
    @Override
    public String group() {
        return shrink ? "IMAGE_SHRINK" : "CLASSIC";
    }
}
