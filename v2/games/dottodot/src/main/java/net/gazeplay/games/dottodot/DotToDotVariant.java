package net.gazeplay.games.dottodot;

import net.gazeplay.sdk.GroupedVariant;

/**
 * v1 {@code DotToDotGameVariant}, same order. "Numbers" and "Order" play the same way in v1 (the numbers are always
 * shown); the dynamic variants adapt the level. Grouped as the v1 tabs: Static, Dynamic. Labels:
 * {@code variant.<NAME>}.
 */
public enum DotToDotVariant implements GroupedVariant {
    NUMBERS(false),
    ORDER(false),
    NUMBER_DYNAMIC(true),
    ORDER_DYNAMIC(true);

    private final boolean dynamic;

    DotToDotVariant(boolean dynamic) {
        this.dynamic = dynamic;
    }

    /** Whether the level adapts to the player (v1 label containing "Dynamic"). */
    public boolean dynamic() {
        return dynamic;
    }

    @Override
    public String group() {
        return dynamic ? "DYNAMIC" : "STATIC";
    }
}
