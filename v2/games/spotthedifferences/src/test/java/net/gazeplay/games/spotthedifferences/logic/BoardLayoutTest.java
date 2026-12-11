package net.gazeplay.games.spotthedifferences.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Sizes and circle positions of v1 {@code SpotTheDifferences.launch} / {@code createDifference}. */
class BoardLayoutTest {

    private static final double EPSILON = 1e-9;

    @Test
    void squarePicturesTakeTwoThirdsOfTheHeight() {
        BoardLayout layout = BoardLayout.of(1920, 1080, 1725, 1725);

        assertThat(layout.fitWidth()).isFalse();
        assertThat(layout.fitSize()).isEqualTo(720);
        assertThat(layout.pictureWidth()).isEqualTo(720);
        assertThat(layout.pictureHeight()).isEqualTo(720);
        assertThat(layout.scale()).isCloseTo(720.0 / 1725, within(EPSILON));
        // v1 leftGap = width / 2 - picture width, rightGap = width / 2 + 5.
        assertThat(layout.leftOrigin()).isEqualTo(240);
        assertThat(layout.rightOrigin()).isEqualTo(965);
    }

    @Test
    void circlesAreScaledFromPicturePixelsAndPlacedOnBothPictures() {
        BoardLayout layout = BoardLayout.of(1920, 1080, 1725, 1725);
        double scale = 720.0 / 1725;
        Puzzle.Difference difference = new Puzzle.Difference(1500, 480, 200);

        BoardLayout.Circle left = layout.left(difference);
        assertThat(left.centerX()).isCloseTo(240 + 1500 * scale, within(EPSILON));
        assertThat(left.centerY()).isCloseTo(480 * scale, within(EPSILON));
        assertThat(left.radius()).isCloseTo(200 * scale, within(EPSILON));

        BoardLayout.Circle right = layout.right(difference);
        assertThat(right.centerX()).isCloseTo(965 + 1500 * scale, within(EPSILON));
        assertThat(right.centerY()).isEqualTo(left.centerY());
        assertThat(right.radius()).isEqualTo(left.radius());
    }

    @Test
    void followsTheSizeOfTheGameArea() {
        BoardLayout layout = BoardLayout.of(1280, 800, 1725, 1725);

        assertThat(layout.pictureHeight()).isCloseTo(1600.0 / 3, within(EPSILON));
        assertThat(layout.leftOrigin()).isCloseTo(640 - 1600.0 / 3, within(EPSILON));
        assertThat(layout.rightOrigin()).isEqualTo(645);
        assertThat(layout.left(new Puzzle.Difference(1725, 1725, 0)).centerY())
            .isCloseTo(1600.0 / 3, within(EPSILON));
    }

    @Test
    void landscapePicturesTakeHalfTheWidth() {
        BoardLayout layout = BoardLayout.of(1920, 1080, 2000, 1000);

        assertThat(layout.fitWidth()).isTrue();
        assertThat(layout.fitSize()).isEqualTo(960);
        assertThat(layout.pictureWidth()).isEqualTo(960);
        assertThat(layout.pictureHeight()).isEqualTo(480);
        assertThat(layout.scale()).isEqualTo(0.48);
        assertThat(layout.leftOrigin()).isZero();
        assertThat(layout.rightOrigin()).isEqualTo(965);
    }

    @Test
    void portraitPicturesTakeTwoThirdsOfTheHeight() {
        BoardLayout layout = BoardLayout.of(1920, 1080, 1000, 2000);

        assertThat(layout.fitWidth()).isFalse();
        assertThat(layout.pictureWidth()).isEqualTo(360);
        assertThat(layout.pictureHeight()).isEqualTo(720);
        assertThat(layout.scale()).isEqualTo(0.36);
        assertThat(layout.leftOrigin()).isEqualTo(600);
    }
}
