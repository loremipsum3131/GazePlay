package net.gazeplay.games.whereisit.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class PictogramRowTest {

    @Test
    void v1SizeAndPlaces() {
        // v1: width / (count + 1), at most 250; shift = width / 2 - (count / 2) * size * 1.1.
        PictogramRow two = new PictogramRow(2, 1280);
        assertThat(two.size()).isEqualTo(250);
        assertThat(two.x(0)).isCloseTo(640 - 275, within(1e-9));
        assertThat(two.x(1)).isCloseTo(640, within(1e-9));

        PictogramRow ten = new PictogramRow(10, 1100);
        assertThat(ten.size()).isEqualTo(100);
        assertThat(ten.x(0)).isCloseTo(550 - 550, within(1e-9));
        assertThat(ten.x(9)).isCloseTo(990, within(1e-9));

        // An odd count: v1 divided as a double.
        assertThat(new PictogramRow(3, 1280).x(0)).isCloseTo(640 - 1.5 * 250 * 1.1, within(1e-9));
        assertThat(PictogramRow.y(380)).isEqualTo(480);
    }

    @Test
    void anEmptyRowIsRefused() {
        assertThatThrownBy(() -> new PictogramRow(0, 100)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PictogramRow(1, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
