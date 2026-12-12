package net.gazeplay.games.labyrinth;

import net.gazeplay.games.labyrinth.logic.Layout.ArrowPlacement;
import net.gazeplay.sdk.GroupedVariant;

/**
 * v1 {@code LabyrinthGameVariant}, same names and order. Labels: {@code variant.<NAME>}. Groups: the v1 tabs
 * "Mouse and cheese" ({@code MouseCategory}) and "Other characters" ({@code OtherCategory}).
 */
public enum LabyrinthVariant implements GroupedVariant {
    LOOK_DESTINATION(ArrowPlacement.DESTINATION, false, false),
    LOOK_LOCAL_ARROWS(ArrowPlacement.AROUND_MOUSE, false, false),
    LOOK_GLOBAL_ARROWS(ArrowPlacement.AROUND_LABYRINTH, false, false),
    SELECT_THEN_LOOK_DESTINATION(null, false, false),
    ANLOOK_DESTINATION(ArrowPlacement.DESTINATION, true, false),
    ANLOOK_LOCAL_ARROWS(ArrowPlacement.AROUND_MOUSE, true, false),
    ANLOOK_GLOBAL_ARROWS(ArrowPlacement.AROUND_LABYRINTH, true, false),
    ANSELECT_THEN_LOOK_DESTINATION(null, true, false),

    OTHER_LOOK_DESTINATION(ArrowPlacement.DESTINATION, false, true),
    OTHER_LOOK_LOCAL_ARROWS(ArrowPlacement.AROUND_MOUSE, false, true),
    OTHER_LOOK_GLOBAL_ARROWS(ArrowPlacement.AROUND_LABYRINTH, false, true),
    OTHER_SELECT_THEN_LOOK_DESTINATION(null, false, true),
    OTHER_ANLOOK_DESTINATION(ArrowPlacement.DESTINATION, true, true),
    OTHER_ANLOOK_LOCAL_ARROWS(ArrowPlacement.AROUND_MOUSE, true, true),
    OTHER_ANLOOK_GLOBAL_ARROWS(ArrowPlacement.AROUND_LABYRINTH, true, true),
    OTHER_ANSELECT_THEN_LOOK_DESTINATION(null, true, true);

    private final ArrowPlacement arrows;
    private final boolean animated;
    private final boolean otherCharacter;

    LabyrinthVariant(ArrowPlacement arrows, boolean animated, boolean otherCharacter) {
        this.arrows = arrows;
        this.animated = animated;
        this.otherCharacter = otherCharacter;
    }

    /** Whether the mouse is moved with arrows (otherwise it is selected, then follows the gaze). */
    public boolean usesArrows() {
        return arrows != null;
    }

    /**
     * Where the arrows are.
     *
     * @throws IllegalStateException for the "select" variants, which have no arrows
     */
    public ArrowPlacement arrows() {
        if (arrows == null) {
            throw new IllegalStateException(this + " has no arrows");
        }
        return arrows;
    }

    /** v1 labels starting with "Anime": the labyrinth is dug before the eyes of the player. */
    public boolean animated() {
        return animated;
    }

    /** v1 {@code OTHER_*}: a random animal goes to a house instead of the mouse to the cheese. */
    public boolean otherCharacter() {
        return otherCharacter;
    }

    /** v1 tabs of the variant dialog. */
    @Override
    public String group() {
        return otherCharacter ? "OTHER" : "MOUSE";
    }
}
