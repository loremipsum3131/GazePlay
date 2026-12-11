package net.gazeplay.games.bubbles.logic;

import net.gazeplay.games.bubbles.BubblesVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class BubbleMotionTest {

    private static final double W = 1920;
    private static final double H = 1080;

    @ParameterizedTest
    @EnumSource(BubblesVariant.class)
    void radiusStaysBetweenOneThirtiethAndOneTwelfthOfTheSmallestSide(BubblesVariant variant) {
        SplittableRandom random = new SplittableRandom(1);
        for (int i = 0; i < 1000; i++) {
            BubbleMotion motion = BubbleMotion.next(variant, W, H, 1, random);
            assertThat(motion.radius()).isBetween(H / 30, H / 12);
        }
    }

    @Test
    void movingBubblesStartAndEndOutsideTheScreen() {
        SplittableRandom random = new SplittableRandom(2);
        for (int i = 0; i < 1000; i++) {
            BubbleMotion top = BubbleMotion.next(BubblesVariant.TOP, W, H, 1, random);
            assertThat(top.startY()).isEqualTo(H);
            assertThat(top.endY() + 2 * top.radius()).isEqualTo(0, within(1e-9));
            assertThat(top.startX()).isBetween(0.0, W - 2 * top.radius());

            BubbleMotion right = BubbleMotion.next(BubblesVariant.RIGHT, W, H, 1, random);
            assertThat(right.startX() + 2 * right.radius()).isEqualTo(0, within(1e-9));
            assertThat(right.endX()).isGreaterThan(W);
        }
    }

    @Test
    void durationIsFourToSevenSecondsDividedByTheSpeedRatio() {
        SplittableRandom random = new SplittableRandom(3);
        for (int i = 0; i < 1000; i++) {
            assertThat(BubbleMotion.next(BubblesVariant.BOTTOM, W, H, 1, random).durationMs()).isBetween(4000.0, 7000.0);
            assertThat(BubbleMotion.next(BubblesVariant.LEFT, W, H, 2, random).durationMs()).isBetween(2000.0, 3500.0);
        }
    }

    @Test
    void fixedBubblesDoNotMove() {
        BubbleMotion fix = BubbleMotion.next(BubblesVariant.FIX, W, H, 1, new SplittableRandom(4));

        assertThat(fix.moves()).isFalse();
        assertThat(fix.endX()).isEqualTo(fix.startX());
        assertThat(fix.startX()).isBetween(fix.radius(), W - fix.radius());
    }

    @Test
    void sameSeedGivesTheSameMotion() {
        assertThat(BubbleMotion.next(BubblesVariant.TOP, W, H, 1, new SplittableRandom(9)))
            .isEqualTo(BubbleMotion.next(BubblesVariant.TOP, W, H, 1, new SplittableRandom(9)));
    }
}
