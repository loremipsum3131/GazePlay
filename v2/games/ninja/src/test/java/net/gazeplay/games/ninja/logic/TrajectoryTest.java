package net.gazeplay.games.ninja.logic;

import net.gazeplay.games.ninja.NinjaVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrajectoryTest {

    private static final double WIDTH = 1280;
    private static final double HEIGHT = 800;
    private static final int SIZE = 100;

    @Test
    void randomLengthIsBetweenOneAndThreeSeconds() {
        SplittableRandom random = new SplittableRandom(5);
        for (int i = 0; i < 1000; i++) {
            assertThat(Trajectory.randomLength(random)).isBetween(1000, 2999);
        }
    }

    @Test
    void baseDurationFollowsTheVariant() {
        assertThat(Trajectory.baseDuration(NinjaVariant.RANDOM, 1500, 3000)).isEqualTo(1500);
        assertThat(Trajectory.baseDuration(NinjaVariant.VERTICAL, 1500, 3000)).isEqualTo(3000);
        assertThat(Trajectory.baseDuration(NinjaVariant.DIAGONAL_UPPER_RIGHT_TO_LOWER_LEFT, 2999, 3000))
            .isEqualTo(5998);
        for (NinjaVariant variant : NinjaVariant.values()) {
            if (variant.isDynamic()) {
                assertThat(Trajectory.baseDuration(variant, 1500, 2600)).isEqualTo(2600);
            }
        }
    }

    @Test
    void dynamicRandomDurationUsesWholeMillisecondsPerPixelOfHeight() {
        // 3000 / 800 = 3.75: 3 ms per pixel.
        assertThat(Trajectory.dynamicRandomDuration(3000, 800, 100.9)).isEqualTo(302);
        // Below one millisecond per pixel: 1 ms per pixel.
        assertThat(Trajectory.dynamicRandomDuration(600, 800, 250.7)).isEqualTo(250);
    }

    @Test
    void linesHaveTheV1Ends() {
        assertThat(Trajectory.backAndForth(NinjaVariant.VERTICAL, 300, 200, WIDTH, HEIGHT, SIZE))
            .isEqualTo(new Trajectory(new Position(300, 100), new Position(300, 700)));
        assertThat(Trajectory.backAndForth(NinjaVariant.HORIZONTAL, 300, 200, WIDTH, HEIGHT, SIZE))
            .isEqualTo(new Trajectory(new Position(100, 200), new Position(1180, 200)));
        assertThat(Trajectory.backAndForth(NinjaVariant.DIAGONAL_UPPER_LEFT_TO_LOWER_RIGHT, 300, 200, WIDTH, HEIGHT,
            SIZE)).isEqualTo(new Trajectory(new Position(100, 100), new Position(1180, 700)));
        assertThat(Trajectory.backAndForth(NinjaVariant.DIAGONAL_UPPER_RIGHT_TO_LOWER_LEFT, 300, 200, WIDTH, HEIGHT,
            SIZE)).isEqualTo(new Trajectory(new Position(1180, 100), new Position(0, 700)));
    }

    @Test
    void dynamicLinesAreTheFixedSpeedOnes() {
        assertThat(Trajectory.backAndForth(NinjaVariant.DYNAMIC_VERTICAL, 300, 200, WIDTH, HEIGHT, SIZE))
            .isEqualTo(Trajectory.backAndForth(NinjaVariant.VERTICAL, 300, 200, WIDTH, HEIGHT, SIZE));
        assertThat(Trajectory.backAndForth(NinjaVariant.DYNAMIC_DIAGONAL_UPPER_LEFT_TO_LOWER_RIGHT, 300, 200, WIDTH,
            HEIGHT, SIZE)).isEqualTo(Trajectory.backAndForth(NinjaVariant.DIAGONAL_UPPER_LEFT_TO_LOWER_RIGHT, 300, 200,
            WIDTH, HEIGHT, SIZE));
        assertThat(Trajectory.backAndForth(NinjaVariant.DYNAMIC_DIAGONAL_UPPER_RIGHT_TO_LOWER_LEFT, 300, 200, WIDTH,
            HEIGHT, SIZE)).isEqualTo(Trajectory.backAndForth(NinjaVariant.DIAGONAL_UPPER_RIGHT_TO_LOWER_LEFT, 300, 200,
            WIDTH, HEIGHT, SIZE));
        // v1 put this line at the height of the target's horizontal position (off screen beyond the height).
        assertThat(Trajectory.backAndForth(NinjaVariant.DYNAMIC_HORIZONTAL, 1200, 200, WIDTH, HEIGHT, SIZE))
            .isEqualTo(new Trajectory(new Position(100, 200), new Position(1180, 200)));
    }

    @ParameterizedTest
    @EnumSource(value = NinjaVariant.class, names = {"RANDOM", "DYNAMIC_RANDOM"})
    void randomVariantsHaveNoLine(NinjaVariant variant) {
        assertThatThrownBy(() -> Trajectory.backAndForth(variant, 0, 0, WIDTH, HEIGHT, SIZE))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void variantFlags() {
        assertThat(NinjaVariant.RANDOM.isRandom()).isTrue();
        assertThat(NinjaVariant.DYNAMIC_RANDOM.isRandom()).isTrue();
        assertThat(NinjaVariant.VERTICAL.isRandom()).isFalse();
        assertThat(NinjaVariant.DYNAMIC_HORIZONTAL.isDynamic()).isTrue();
        assertThat(NinjaVariant.HORIZONTAL.isDynamic()).isFalse();
    }
}
