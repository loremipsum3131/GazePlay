package net.gazeplay.games.scratchcard.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PictureLayoutTest {

    @Test
    void aPortraitPictureIsCentredAtFullHeight() {
        PictureLayout layout = PictureLayout.of(566, 800, 1920, 1080);

        assertThat(layout.width()).isCloseTo(764.1, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(layout.x()).isCloseTo((1920 - 764.1) / 2, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(layout.y()).isZero();
        assertThat(layout.height()).isEqualTo(1080);
    }

    @Test
    void aWidePictureOverflowsOnBothSides() {
        PictureLayout layout = PictureLayout.of(800, 200, 1000, 500);

        assertThat(layout.width()).isEqualTo(2000);
        assertThat(layout.x()).isEqualTo(-500);
        assertThat(layout.height()).isEqualTo(500);
    }

    @Test
    void aPictureOfTheAreaRatioFillsIt() {
        assertThat(PictureLayout.of(1920, 1080, 1280, 720)).isEqualTo(new PictureLayout(0, 0, 1280, 720));
    }
}
