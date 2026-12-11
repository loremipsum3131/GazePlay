package net.gazeplay.games.literacy.logic;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LayoutTest {

    @Test
    void theQuestionIsPlacedAsInV1AndDropsBelowTheArea() {
        QuestionLayout layout = QuestionLayout.of(1920, 1080, 120, 16);

        assertThat(layout.x()).isEqualTo(1920 / 2d - 240);
        assertThat(layout.y()).isEqualTo(540 - 8);
        assertThat(layout.dropY()).isCloseTo(972 - 532 + 48, Offset.offset(1e-9));
        assertThat(layout.y() + layout.dropY()).isGreaterThan(1080 * 0.9);
    }

    @Test
    void aPortraitPictureIsCentredAtFullHeight() {
        PictureLayout layout = PictureLayout.of(566, 800, 1920, 1080);

        assertThat(layout.width()).isCloseTo(764.1, Offset.offset(1e-9));
        assertThat(layout.x()).isCloseTo((1920 - 764.1) / 2, Offset.offset(1e-9));
        assertThat(layout.y()).isZero();
        assertThat(layout.height()).isEqualTo(1080);
    }

    @Test
    void aWidePictureOverflowsOnBothSides() {
        PictureLayout layout = PictureLayout.of(800, 200, 1000, 500);

        assertThat(layout.width()).isEqualTo(2000);
        assertThat(layout.x()).isEqualTo(-500);
    }
}
