package net.gazeplay.games.bottle;

import net.gazeplay.games.bottle.logic.BottleSize;
import net.gazeplay.sdk.GroupedVariant;

/**
 * Number and size of the bottles (v1 {@code BottleGameVariantGenerator}: {@code IntStringGameVariant(count, type)}),
 * grouped as the v1 tabs of the variant dialog, in their order: Tiny, Small, Normal, High, Big, Infinity.
 * Labels: {@code variant.<NAME>} ("4 normal bottles"), groups: {@code group.<GROUP>}.
 */
public enum BottleVariant implements GroupedVariant {
    TINY_4(4, BottleSize.TINY, false),
    TINY_8(8, BottleSize.TINY, false),
    TINY_12(12, BottleSize.TINY, false),
    TINY_16(16, BottleSize.TINY, false),
    SMALL_4(4, BottleSize.SMALL, false),
    SMALL_8(8, BottleSize.SMALL, false),
    SMALL_12(12, BottleSize.SMALL, false),
    SMALL_16(16, BottleSize.SMALL, false),
    NORMAL_4(4, BottleSize.NORMAL, false),
    NORMAL_8(8, BottleSize.NORMAL, false),
    NORMAL_12(12, BottleSize.NORMAL, false),
    NORMAL_16(16, BottleSize.NORMAL, false),
    HIGH_4(4, BottleSize.HIGH, false),
    HIGH_8(8, BottleSize.HIGH, false),
    HIGH_12(12, BottleSize.HIGH, false),
    HIGH_16(16, BottleSize.HIGH, false),
    BIG_4(4, BottleSize.BIG, false),
    BIG_8(8, BottleSize.BIG, false),
    BIG_12(12, BottleSize.BIG, false),
    BIG_16(16, BottleSize.BIG, false),
    INFINITY_4(4, BottleSize.NORMAL, true),
    INFINITY_8(8, BottleSize.NORMAL, true),
    INFINITY_12(12, BottleSize.NORMAL, true),
    INFINITY_16(16, BottleSize.NORMAL, true);

    private final int count;
    private final BottleSize size;
    private final boolean endless;

    BottleVariant(int count, BottleSize size, boolean endless) {
        this.count = count;
        this.size = size;
        this.endless = endless;
    }

    /** Number of bottles. */
    public int count() {
        return count;
    }

    public BottleSize size() {
        return size;
    }

    /** v1 "InfinityBottles": a broken bottle comes back after 2.5 s and the game never ends. */
    public boolean endless() {
        return endless;
    }

    @Override
    public String group() {
        return endless ? "INFINITY" : size.name();
    }
}
