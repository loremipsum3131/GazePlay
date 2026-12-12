package net.gazeplay.games.biboulejump.logic;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class JumpTest {

    private static final double W = 1280;
    private static final double H = 800;

    private static Jump jump(boolean moving, long seed) {
        return new Jump(W, H, moving, new Random(seed), 0);
    }

    @Test
    void bibouleStartsInTheMiddleAboveACloud() {
        Jump jump = jump(false, 1);
        assertThat(jump.x()).isEqualTo(W / 2);
        assertThat(jump.y()).isEqualTo(H / 2);
        assertThat(jump.size()).isEqualTo(H / 6);
        Platform first = jump.platforms().get(0);
        assertThat(first.kind()).isEqualTo(Platform.Kind.CLOUD);
        assertThat(first.x() + first.width() / 2).isEqualTo(W / 2 + H / 12);
        assertThat(first.width()).isEqualTo(W / 7);
        assertThat(first.height()).isEqualTo(H / 10);
        // Platforms up to one screen above the top.
        assertThat(jump.platforms().stream().mapToDouble(Platform::y).min().orElseThrow()).isLessThan(0);
    }

    @Test
    void bibouleFallsAndBouncesOnTheCloudUnderIt() {
        Jump jump = jump(false, 2);
        jump.lookAt(W / 2 + H / 12);
        boolean bounced = false;
        for (int i = 0; i < 200 && !bounced; i++) {
            Jump.Step step = jump.step(16);
            bounced = !step.bounces().isEmpty();
            if (bounced) {
                assertThat(step.bounces().get(0).sound()).isEqualTo("sounds/bounce.mp3");
            }
        }
        assertThat(bounced).isTrue();
        assertThat(jump.verticalSpeed()).isEqualTo(-Jump.TERMINAL_VELOCITY * 3);
    }

    @Test
    void gravityIsCappedAtTheTerminalVelocity() {
        // A layout where no cloud is under Biboule's feet at the start (v1 may draw one there).
        Jump jump = java.util.stream.LongStream.range(0, 100).mapToObj(seed -> jump(false, seed))
            .filter(candidate -> candidate.platforms().stream()
                .noneMatch(p -> p.collides(W / 2 + H / 24, H / 2 + H / 9, H / 12, H / 18 + 1)))
            .findFirst().orElseThrow();
        jump.step(10);
        assertThat(jump.verticalSpeed()).isCloseTo(0.05, within(1e-9));
        jump.step(1000);
        assertThat(jump.isDead()).isTrue();
    }

    @Test
    void bibouleGoesTowardsThePointLookedAtButNotWithinFivePixels() {
        Jump jump = jump(false, 4);
        double centre = W / 2 + H / 12;
        jump.lookAt(centre + 100);
        jump.step(10);
        assertThat(jump.x()).isCloseTo(W / 2 + Jump.MAX_LATERAL_SPEED * 10, within(1e-9));
        Jump still = jump(false, 4);
        still.lookAt(centre + 5);
        still.step(10);
        assertThat(still.x()).isEqualTo(W / 2);
    }

    @Test
    void climbingAboveTheUpperThirdScrollsAndScores() {
        Jump jump = jump(false, 5);
        jump.lookAt(W / 2 + H / 12);
        int increments = 0;
        for (int i = 0; i < 300; i++) {
            Jump.Step step = jump.step(16);
            increments += step.scoreIncrement();
            assertThat(jump.y()).isGreaterThanOrEqualTo(H / 3 - 1e-9);
        }
        assertThat(jump.score()).isPositive().isEqualTo(increments);
    }

    @Test
    void fallingOutOfTheScreenEndsTheGame() {
        Jump jump = jump(false, 6);
        Jump.Step step = jump.step(2000);
        assertThat(step.died()).isTrue();
        assertThat(jump.isDead()).isTrue();
        Jump.Step after = jump.step(16);
        assertThat(after.died()).isFalse();
        assertThat(after.bounces()).isEmpty();
    }

    @Test
    void onlyTheMovingVariantHasMovingClouds() {
        long moving = 0;
        long fixed = 0;
        for (long seed = 0; seed < 20; seed++) {
            moving += jump(true, seed).platforms().stream().filter(p -> p.kind() == Platform.Kind.MOVING_CLOUD).count();
            fixed += jump(false, seed).platforms().stream().filter(p -> p.kind() == Platform.Kind.MOVING_CLOUD).count();
        }
        assertThat(moving).isPositive();
        assertThat(fixed).isZero();
    }

    @Test
    void aMovingCloudGoesBackAndForthOverHalfTheFreeWidthInFourSeconds() {
        double width = 180;
        // Drawn on the right (x > 3/4 of the free width 1100): it moves between x - 550 and x.
        Platform cloud = Platform.moving(1000, 0, width, 80, 0, W, 0);
        double left = 1000 - 550;
        double right = left + 550;
        double start = (right % 5) * 2 / 5;
        cloud.animate(0);
        assertThat(cloud.x()).isCloseTo(left + 550 * start / 2, within(1e-9));
        cloud.animate(2 - start);
        assertThat(cloud.x()).isCloseTo(right, within(1e-9));
        cloud.animate(3 - start);
        assertThat(cloud.x()).isCloseTo(left + 275, within(1e-9));
        cloud.animate(4 - start);
        assertThat(cloud.x()).isCloseTo(left, within(1e-9));
        // Drawn on the left quarter: between 0 and half the free width.
        Platform leftCloud = Platform.moving(100, 0, width, 80, 0, W, 0);
        // Right limit 550, a multiple of 5: it starts on the left.
        leftCloud.animate(0);
        assertThat(leftCloud.x()).isCloseTo(0, within(1e-9));
        leftCloud.animate(1);
        assertThat(leftCloud.x()).isCloseTo(275, within(1e-9));
        // Elsewhere, the start depends on the right limit (v1 playFrom): 1012 % 5 = 2, so 0.8 s in.
        Platform shifted = Platform.moving(1012, 0, width, 80, 0, W, 0);
        shifted.animate(0);
        assertThat(shifted.x()).isCloseTo(1012 - 550 + 550 * 0.8 / 2, within(1e-9));
    }

    @Test
    void bouncePadsBounceTwiceAsHigh() {
        Platform pad = new Platform(Platform.Kind.BOUNCEPAD, 0, 100, 36, 26, 0);
        assertThat(pad.bounceFactor()).isEqualTo(6);
        assertThat(pad.sound()).isEqualTo("sounds/boing.mp3");
        // Its collider is all of it; a cloud's is its lower half.
        assertThat(pad.collides(0, 90, 10, 11)).isTrue();
        Platform cloud = new Platform(Platform.Kind.CLOUD, 0, 100, 36, 26, 0);
        assertThat(cloud.collides(0, 90, 10, 11)).isFalse();
        assertThat(cloud.collides(0, 110, 10, 4)).isTrue();
    }
}
