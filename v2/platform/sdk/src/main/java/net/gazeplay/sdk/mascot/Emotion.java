package net.gazeplay.sdk.mascot;

import java.util.Locale;

/**
 * The 15 expressions of BlooBloop (one SVG of the kit each). An emotion changes the face (eyes, pupils, brows,
 * mouth) and the default arm pose, never the body, the colours or a running animation.
 * <p>
 * Negative emotions ({@link #SAD}, {@link #SULKY}, {@link #TIRED}) exist for games about expressions: they must
 * never punish a failure or a missing answer, and the absence of gaze is never read as an emotion.
 */
public enum Emotion {
    NEUTRAL, HAPPY, LAUGH, MISCHIEVOUS, SURPRISED, CURIOUS, AMAZED, PROUD, ENCOURAGING, LOVE, SAD, SULKY, TIRED,
    SLEEPING, AWAKE;

    /** Name of the SVG file of the kit: {@code happy.svg}. */
    String resourceName() {
        return name().toLowerCase(Locale.ROOT) + ".svg";
    }
}
