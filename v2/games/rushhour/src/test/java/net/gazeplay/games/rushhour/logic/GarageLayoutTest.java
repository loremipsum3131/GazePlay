package net.gazeplay.games.rushhour.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GarageLayoutTest {

    @Test
    void inALandscapeAreaTheHeightGivesTheCellAndTheGroundIsCentred() {
        GarageLayout layout = GarageLayout.of(1920, 1080);
        assertThat(layout.cell()).isEqualTo(135);
        assertThat(layout.x()).isEqualTo(420);
        assertThat(layout.y()).isZero();

        // Whole pixels: 1003 / 8 = 125.375 gives cells of 125.
        GarageLayout odd = GarageLayout.of(1280, 1003);
        assertThat(odd.cell()).isEqualTo(125);
        assertThat(odd.x()).isEqualTo(140);
        assertThat(odd.y()).isEqualTo(1.5);
    }

    @Test
    void inAPortraitOrSquareAreaTheWidthGivesTheCell() {
        GarageLayout portrait = GarageLayout.of(600, 1000);
        assertThat(portrait.cell()).isEqualTo(75);
        assertThat(portrait.x()).isZero();
        assertThat(portrait.y()).isEqualTo(200);
        assertThat(GarageLayout.of(803, 803).cell()).isEqualTo(100);
    }

    @Test
    void theGarageStartsOneCellInsideTheGround() {
        GarageLayout layout = GarageLayout.of(1280, 800);
        assertThat(layout.position(0)).isEqualTo(100);
        assertThat(layout.position(5)).isEqualTo(600);
        assertThat(layout.position(Garage.DOOR_COLUMN)).isEqualTo(700);
        assertThat(GarageLayout.groundWidth(100)).isEqualTo(800);
        assertThat(GarageLayout.groundHeight(100)).isEqualTo(800);
    }
}
