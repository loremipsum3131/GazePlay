package net.gazeplay.games.colors.logic;

import java.util.List;

/** The v1 colours (opaque ARGB): the tool box ({@code ColorToolBox}) and the custom colours ({@code CustomColorPicker}). */
public final class Palette {

    /** v1 tool box: red, blue, green, white, dark goldenrod; the first one is selected at the start. */
    public static final List<Integer> TOOL_BOX = List.of(0xFFFF0000, 0xFF0000FF, 0xFF008000, 0xFFFFFFFF, 0xFFB8860B);

    /**
     * v1 {@code COLOR_LIST}: burlywood, dark cyan, blue violet, brown, cadet blue, dark grey, dark orange, gold, lime
     * green, royal blue, sienna, yellow green.
     */
    public static final List<Integer> CUSTOM = List.of(0xFFDEB887, 0xFF008B8B, 0xFF8A2BE2, 0xFFA52A2A, 0xFF5F9EA0,
        0xFFA9A9A9, 0xFFFF8C00, 0xFFFFD700, 0xFF32CD32, 0xFF4169E1, 0xFFA0522D, 0xFF9ACD32);

    /** v1 {@code NB_COLOR_PER_ROW}. */
    public static final int CUSTOM_PER_ROW = 5;

    /** v1 {@code NB_COLORS_DISPLAYED}: colour boxes shown in the tool box under the custom box. */
    public static final int TOOL_BOX_SHOWN = 5;

    /** Custom colours shown: v1 fills whole rows only ({@code 12 / 5} rows of 5), the last two never appear. */
    public static final int CUSTOM_SHOWN = CUSTOM.size() / CUSTOM_PER_ROW * CUSTOM_PER_ROW;

    /** v1 white of the custom box before a custom colour is chosen. */
    public static final int CUSTOM_BOX_START = 0xFFFFFFFF;

    private Palette() {
    }
}
