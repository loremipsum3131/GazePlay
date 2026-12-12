package net.gazeplay.games.bottle.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class BottleLogicTest {

    @Test
    void oneBallAtATimeAndTheGameEndsWhenEveryBottleIsBroken() {
        Shooting shooting = new Shooting(2, false);
        assertThat(shooting.tryThrow()).isTrue();
        assertThat(shooting.tryThrow()).isFalse();
        assertThat(shooting.landed()).isFalse();
        assertThat(shooting.score()).isEqualTo(1);
        assertThat(shooting.tryThrow()).isTrue();
        assertThat(shooting.landed()).isTrue();
        assertThat(shooting.score()).isEqualTo(2);
    }

    @Test
    void endlessBottlesNeverEndTheGame() {
        Shooting shooting = new Shooting(1, true);
        for (int i = 1; i <= 5; i++) {
            assertThat(shooting.tryThrow()).isTrue();
            assertThat(shooting.landed()).isFalse();
            assertThat(shooting.score()).isEqualTo(i);
        }
    }

    @Test
    void aBottleComingBackAllowsAnotherThrowAsInV1() {
        Shooting shooting = new Shooting(4, true);
        assertThat(shooting.tryThrow()).isTrue();
        shooting.bottleBack();
        assertThat(shooting.tryThrow()).isTrue();
    }

    @Test
    void v1PlacesOfFourNormalBottles() {
        BottleLayout layout = new BottleLayout(1200, 840, 4, BottleSize.NORMAL);
        assertThat(layout.bottleWidth()).isEqualTo(100);
        assertThat(layout.bottleHeight()).isEqualTo(140);
        // Two per shelf: spacing (1200 - 240) / 3 = 320.
        assertThat(layout.bottleX(0)).isCloseTo(120 + 320 - 50, within(1e-9));
        assertThat(layout.bottleX(1)).isCloseTo(120 + 640 - 50, within(1e-9));
        assertThat(layout.bottleX(2)).isCloseTo(120 + 320 - 50, within(1e-9));
        assertThat(layout.bottleY(0)).isCloseTo(120, within(1e-9));
        assertThat(layout.bottleY(2)).isCloseTo(120 + 240, within(1e-9));
        assertThat(layout.ballRadius()).isCloseTo(15, within(1e-9));
        assertThat(layout.shelfY(0)).isCloseTo(260, within(1e-9));
        assertThat(layout.shelfY(1)).isCloseTo(500, within(1e-9));
        assertThat(layout.shelfX()).isEqualTo(120);
        assertThat(layout.shelfWidth()).isEqualTo(960);
        assertThat(layout.shelfHeight()).isEqualTo(42);
    }

    @Test
    void bottlesRestOnTheirShelfWhateverTheirSize() {
        for (BottleSize size : BottleSize.values()) {
            BottleLayout layout = new BottleLayout(1280, 800, 12, size);
            assertThat(layout.bottleY(0) + layout.bottleHeight()).isCloseTo(layout.shelfY(0), within(1e-9));
            assertThat(layout.bottleY(11) + layout.bottleHeight()).isCloseTo(layout.shelfY(1), within(1e-9));
        }
        assertThat(new BottleLayout(1200, 800, 8, BottleSize.TINY).bottleWidth()).isEqualTo(50);
        assertThat(new BottleLayout(1200, 800, 8, BottleSize.HIGH).bottleHeight()).isEqualTo(200);
    }
}
