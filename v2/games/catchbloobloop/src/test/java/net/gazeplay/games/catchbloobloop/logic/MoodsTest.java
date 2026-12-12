package net.gazeplay.games.catchbloobloop.logic;

import net.gazeplay.sdk.mascot.Emotion;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;
import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

class MoodsTest {

    @Test
    void neverANegativeOrSleepyFaceAndNeverTheTickleFace() {
        assertThat(Moods.WAITING).doesNotContain(Emotion.SAD, Emotion.SULKY, Emotion.TIRED, Emotion.SLEEPING,
            Emotion.NEUTRAL, Moods.TICKLED);
        assertThat(Moods.WAITING).doesNotHaveDuplicates();
        assertThat(Moods.TICKLED).isEqualTo(Emotion.LAUGH);
    }

    @Test
    void eachFaceDiffersFromThePreviousOneAndAllAreUsed() {
        SplittableRandom random = new SplittableRandom(5);
        Set<Emotion> seen = EnumSet.noneOf(Emotion.class);
        Emotion previous = Moods.next(random, null);
        for (int i = 0; i < 1000; i++) {
            Emotion next = Moods.next(random, previous);
            assertThat(next).isNotEqualTo(previous).isIn(Moods.WAITING);
            seen.add(next);
            previous = next;
        }
        assertThat(seen).containsExactlyInAnyOrderElementsOf(Moods.WAITING);
    }

    @Test
    void aPreviousFaceOutsideTheWaitingOnesExcludesNothing() {
        SplittableRandom random = new SplittableRandom(9);
        Set<Emotion> seen = EnumSet.noneOf(Emotion.class);
        for (int i = 0; i < 500; i++) {
            seen.add(Moods.next(random, Emotion.LAUGH));
        }
        assertThat(seen).containsExactlyInAnyOrderElementsOf(Moods.WAITING);
    }
}
