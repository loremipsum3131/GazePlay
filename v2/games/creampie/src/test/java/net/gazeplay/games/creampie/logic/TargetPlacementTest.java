package net.gazeplay.games.creampie.logic;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

class TargetPlacementTest {

    @Test
    void targetsStayAwayFromTheEdgesAndAboveTheHand() {
        SplittableRandom random = new SplittableRandom(1);
        double radius = 100;
        for (int i = 0; i < 2000; i++) {
            double[] centre = TargetPlacement.nextCentre(1920, 1080, radius, random);
            assertThat(centre[0]).isBetween(radius * 1.6, 1920 - radius * 1.6);
            assertThat(centre[1]).isBetween(radius * 1.6, 1080 * 0.8 - radius * 1.6);
        }
    }

    @Test
    void tooSmallAreaGivesTheTopLeftMargin() {
        assertThat(TargetPlacement.nextCentre(200, 200, 100, new SplittableRandom(2))).containsExactly(160, 160);
    }

    @Test
    void sameSeedSamePositions() {
        assertThat(TargetPlacement.nextCentre(1920, 1080, 80, new SplittableRandom(7)))
            .containsExactly(TargetPlacement.nextCentre(1920, 1080, 80, new SplittableRandom(7)));
    }
}
