package net.gazeplay.games.labyrinth.logic;

import net.gazeplay.games.labyrinth.logic.Maze.Cell;

import java.util.Objects;

/**
 * Rules of the "select the mouse then look at the destination box" variants (v1 {@code MouseV4}): a fixation on
 * the mouse selects it; then the gaze entering a free neighbouring cell moves the mouse there at once (no
 * fixation), so the mouse follows the gaze; entering a cell that is not next to the mouse deselects it; entering a
 * neighbouring wall does nothing. The mouse's own cell is ignored.
 */
public final class SelectThenLook {

    /** What the gaze entering a cell does. */
    public enum Outcome {
        /** Nothing. */
        NONE,
        /** The mouse moved to the cell ({@link Chase#moveTo}). */
        MOVED,
        /** The mouse moved to the cell and reached the cheese. */
        REACHED_CHEESE,
        /** The mouse is no longer selected. */
        DESELECTED
    }

    private final Chase chase;
    private boolean selected;

    public SelectThenLook(Chase chase) {
        this.chase = Objects.requireNonNull(chase, "chase");
    }

    /** Whether the mouse is selected. */
    public boolean isSelected() {
        return selected;
    }

    /** Whether a fixation on the mouse that starts now may select it (v1: only while not selected). */
    public boolean canSelect() {
        return !selected;
    }

    /** The fixation on the mouse completed. */
    public void select() {
        selected = true;
    }

    /** Whether events of {@code cell} are ignored (v1 {@code isCurrentBox}: the mouse's cell, enter and exit). */
    public boolean ignores(Cell cell) {
        return chase.mouse().equals(cell);
    }

    /** v1 {@code GAZE_ENTERED} / {@code MOUSE_ENTERED} on the box of {@code cell}. */
    public Outcome entered(Cell cell) {
        if (ignores(cell) || !selected) {
            return Outcome.NONE;
        }
        if (chase.canGoTo(cell)) {
            return chase.moveTo(cell) ? Outcome.REACHED_CHEESE : Outcome.MOVED;
        }
        if (!chase.isNextToMouse(cell)) {
            selected = false;
            return Outcome.DESELECTED;
        }
        return Outcome.NONE;
    }
}
