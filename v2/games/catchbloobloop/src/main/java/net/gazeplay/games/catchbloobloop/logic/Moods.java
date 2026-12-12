package net.gazeplay.games.catchbloobloop.logic;

import net.gazeplay.sdk.mascot.Emotion;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The faces BlooBloop shows while he waits to be caught: always positive and cheeky, never twice the same in a row.
 * {@link Emotion#LAUGH} is kept for the tickling, and the negative or sleepy emotions are never used (the absence
 * of gaze is never read as an emotion of the child).
 */
public final class Moods {

    /** The waiting faces, in no particular order. */
    public static final List<Emotion> WAITING = List.of(Emotion.MISCHIEVOUS, Emotion.HAPPY, Emotion.AMAZED,
        Emotion.CURIOUS, Emotion.SURPRISED, Emotion.LOVE, Emotion.AWAKE, Emotion.ENCOURAGING, Emotion.PROUD);
    /** The face of a tickled BlooBloop. */
    public static final Emotion TICKLED = Emotion.LAUGH;
    /** The face of a caught BlooBloop, while he celebrates. */
    public static final Emotion CAUGHT = Emotion.HAPPY;

    private Moods() {
    }

    /** A waiting face other than {@code previous} (any of them when {@code previous} is null). */
    public static Emotion next(RandomGenerator random, Emotion previous) {
        int skipped = previous == null ? -1 : WAITING.indexOf(previous);
        int index = random.nextInt(skipped < 0 ? WAITING.size() : WAITING.size() - 1);
        // Skips the previous face: the faces after it move down by one.
        if (skipped >= 0 && index >= skipped) {
            index++;
        }
        return WAITING.get(index);
    }
}
