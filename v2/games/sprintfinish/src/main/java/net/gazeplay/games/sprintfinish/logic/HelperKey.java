package net.gazeplay.games.sprintfinish.logic;

/** Keys of the helper player when the cat follows the pointer (v1 {@code SprintFinishMouse}). */
public enum HelperKey {
    /** v1 key A: holds the nearest dog until released. */
    STOP_DOG,
    /** v1 key Z: charges the nearest switch while held. */
    SWITCH,
    /** v1 key E: holds the nearest moving wall until released. */
    STOP_WALL
}
