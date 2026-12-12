package net.gazeplay.games.cassebrique;

import net.gazeplay.games.cassebrique.logic.Layout;

/** v1 {@code CasseBriqueGameVariant}, same order. Labels: {@code variant.<NAME>} (v1 keys Bloc, Space, Arc, Smiley). */
public enum CasseBriqueVariant {
    BLOC(Layout.BLOC),
    SPACE(Layout.SPACE),
    ARC(Layout.ARC),
    SMILEY(Layout.SMILEY);

    private final Layout layout;

    CasseBriqueVariant(Layout layout) {
        this.layout = layout;
    }

    Layout layout() {
        return layout;
    }
}
