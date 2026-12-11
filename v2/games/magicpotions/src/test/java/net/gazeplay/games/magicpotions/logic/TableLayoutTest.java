package net.gazeplay.games.magicpotions.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TableLayoutTest {

    /** v1 formulas for a 1260 x 800 game area. */
    private final TableLayout layout = new TableLayout(1260, 800);

    @Test
    void thePotionsStandInARowAtTheBottomRight() {
        assertThat(layout.potionWidth()).isEqualTo(140);
        assertThat(layout.potionHeight()).isEqualTo(200);
        assertThat(layout.potionX(Primary.BLUE)).isEqualTo(1080);
        assertThat(layout.potionX(Primary.YELLOW)).isEqualTo(1080 - 210);
        assertThat(layout.potionX(Primary.RED)).isEqualTo(1080 - 420);
        assertThat(layout.potionY()).isEqualTo(800 - 200 - 10);
    }

    @Test
    void theCustomerAndItsRequest() {
        assertThat(layout.customerX(670)).isEqualTo(840 - 335);
        assertThat(layout.requestCentreX()).isCloseTo(926.1, within(1e-9));
        assertThat(layout.requestCentreY(422)).isCloseTo(177.24, within(1e-9));
        assertThat(layout.requestRadius(422)).isCloseTo(97.06, within(1e-9));
    }

    @Test
    void theCauldronAndThePour() {
        assertThat(layout.cauldronX()).isEqualTo(360);
        assertThat(layout.cauldronY(136)).isEqualTo(664);
        assertThat(layout.brewCentreX(150)).isEqualTo(435);
        assertThat(layout.brewCentreY(150)).isEqualTo(700);
        assertThat(layout.brewRadiusX(136)).isEqualTo(68);
        assertThat(layout.brewRadiusY(150)).isEqualTo(37.5);
        assertThat(layout.pourX(150)).isEqualTo(485);
    }

    @Test
    void theExplosionStandsCentredOnTheBottom() {
        assertThat(layout.explosionX(700)).isEqualTo(280);
        assertThat(layout.explosionY(316)).isEqualTo(484);
    }
}
