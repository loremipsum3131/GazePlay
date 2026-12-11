package net.gazeplay.games.moles.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FieldLayoutTest {

    private static final FieldLayout FIELD = new FieldLayout(1000, 500);

    @Test
    void sizesAreFractionsOfTheArea() {
        assertThat(FIELD.moleWidth()).isCloseTo(130, within(1e-9));
        assertThat(FIELD.moleHeight()).isCloseTo(70, within(1e-9));
        assertThat(FIELD.rise()).isCloseTo(80, within(1e-9));
    }

    @Test
    void holesAreTheV1Placement() {
        assertThat(FIELD.holeX(0)).isCloseTo(50, within(1e-9));
        assertThat(FIELD.holeY(0)).isCloseTo(0.190 * 500 + 80, within(1e-9));
        assertThat(FIELD.holeX(5)).isCloseTo(468, within(1e-9));
        assertThat(FIELD.holeY(5)).isCloseTo(0.465 * 500 + 80, within(1e-9));
        assertThat(FIELD.holeX(9)).isCloseTo(670, within(1e-9));
        assertThat(FIELD.holeY(9)).isCloseTo(0.59 * 500 + 80, within(1e-9));
    }

    @Test
    void everyMoleOutStaysInTheArea() {
        for (int hole = 0; hole < FieldLayout.HOLES; hole++) {
            assertThat(FIELD.holeX(hole)).isBetween(0.0, 1000 - FIELD.moleWidth());
            assertThat(FIELD.holeY(hole) - FIELD.rise()).isBetween(0.0, 500 - FIELD.moleHeight());
        }
    }

    @Test
    void groundBrightnessAndScoreAreThoseOfV1() {
        assertThat(Appearance.groundBrightness(true, true)).isEqualTo(0.5);
        assertThat(Appearance.groundBrightness(true, false)).isEqualTo(0);
        assertThat(Appearance.groundBrightness(false, true)).isEqualTo(1);
        assertThat(Appearance.groundBrightness(false, false)).isEqualTo(-1);
        assertThat(Appearance.scoreText("Score", 3)).isEqualTo("Score:3");
    }
}
