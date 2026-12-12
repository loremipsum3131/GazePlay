package net.gazeplay.sdk.mascot;

/**
 * Animations of BlooBloop: transformations of groups (whole body, arms, eyes), never a replacement of shapes, so
 * that an emotion or a colour changed meanwhile is kept. None of them flashes, none repeats faster than 3 Hz, and
 * only {@link #IDLE} lasts until stopped (never started by the component itself).
 */
public enum MascotAnimation {
    /** Light breathing (body scaled by 2.5 % over 1.6 s, back and forth) until stopped. Optional. */
    IDLE,
    /** One natural blink (180 ms). */
    BLINK,
    /** One or two soft hops (800 ms). */
    CELEBRATE,
    /** The right eye closes for a moment (500 ms). */
    WINK,
    /** The right arm waves twice (1.25 s). */
    WAVE,
    /** Moderate squash then stretch of the body (500 ms). */
    SQUASH_STRETCH,
    /** Rises from behind the bottom edge of its box (700 ms). */
    PEEK,
    /** Turns an arm and the eyes towards a target, holds, then comes back (1.8 s). */
    POINT
}
