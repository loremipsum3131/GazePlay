package net.gazeplay.games.catchbloobloop.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CoverTest {

    @Test
    void aWideAreaCutsTheTopAndBottomEqually() {
        Cover.Crop crop = Cover.crop(1536, 1024, 1920, 1080);
        assertThat(crop.width()).isEqualTo(1536);
        assertThat(crop.height()).isCloseTo(864, within(1e-9));
        assertThat(crop.y()).isCloseTo(80, within(1e-9));
        assertThat(crop.x()).isZero();
    }

    @Test
    void aTallAreaCutsTheSidesEqually() {
        Cover.Crop crop = Cover.crop(1536, 1024, 800, 1000);
        assertThat(crop.height()).isEqualTo(1024);
        assertThat(crop.width()).isCloseTo(819.2, within(1e-9));
        assertThat(crop.x()).isCloseTo((1536 - 819.2) / 2, within(1e-9));
    }

    @Test
    void theCropAlwaysHasTheProportionsOfTheArea() {
        for (double[] area : new double[][] {{1280, 800}, {1024, 768}, {2560, 1080}, {600, 900}}) {
            Cover.Crop crop = Cover.crop(1536, 1024, area[0], area[1]);
            assertThat(crop.width() / crop.height()).isCloseTo(area[0] / area[1], within(1e-9));
            assertThat(crop.x()).isBetween(0.0, 1536.0);
            assertThat(crop.y()).isBetween(0.0, 1024.0);
            assertThat(crop.x() + crop.width()).isLessThanOrEqualTo(1536 + 1e-9);
            assertThat(crop.y() + crop.height()).isLessThanOrEqualTo(1024 + 1e-9);
        }
    }

    @Test
    void anEmptyAreaShowsTheWholePicture() {
        assertThat(Cover.crop(1536, 1024, 0, 0)).isEqualTo(new Cover.Crop(0, 0, 1536, 1024));
    }

    @Test
    void theScaleCoversBothSides() {
        assertThat(Cover.scale(1536, 1024, 1920, 1080)).isEqualTo(1.25);
        assertThat(Cover.scale(1536, 1024, 768, 1024)).isEqualTo(1);
    }
}
