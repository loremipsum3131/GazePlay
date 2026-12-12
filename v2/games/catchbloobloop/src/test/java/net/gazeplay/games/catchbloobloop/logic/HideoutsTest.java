package net.gazeplay.games.catchbloobloop.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.EnumSet;
import java.util.Set;
import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;

class HideoutsTest {

    private static final double WIDTH = 1920;
    private static final double HEIGHT = 1080;
    private static final Hideouts.Box MENU = new Hideouts.Box(WIDTH - 210, 0, 210, 160);
    private static final Hideouts.Box SCREEN = new Hideouts.Box(0, 0, WIDTH, HEIGHT);

    @ParameterizedTest
    @ValueSource(doubles = {240, 410, 600, 777})
    void atLeastSeventyPercentVisibleOnScreenClearOfTheMenuAndLeaningInwards(double side) {
        SplittableRandom random = new SplittableRandom(21);
        Set<Hideouts.Kind> kinds = EnumSet.noneOf(Hideouts.Kind.class);
        Spots.Spot previous = null;
        for (int i = 0; i < 2000; i++) {
            Hideouts.Hideout hideout = Hideouts.next(random, WIDTH, HEIGHT, side, MENU, previous);
            Hideouts.Box box = new Hideouts.Box(hideout.centre().x() - side / 2, hideout.centre().y() - side / 2,
                side, side);
            Hideouts.Box visible = hideout.visible();
            assertThat(visible).isEqualTo(box.clip(SCREEN));
            assertThat(visible.area()).isGreaterThanOrEqualTo(Hideouts.MIN_VISIBLE * side * side - 1e-6);
            assertThat(visible.area()).as("partly hidden").isLessThan(side * side);
            assertThat(visible.intersects(MENU)).isFalse();
            assertThat(Math.min(visible.width(), visible.height())).as("large enough to look at")
                .isGreaterThanOrEqualTo(0.7 * side);
            if (hideout.kind().outX < 0) {
                assertThat(hideout.tilt()).isEqualTo(Hideouts.TILT);
            } else if (hideout.kind().outX > 0) {
                assertThat(hideout.tilt()).isEqualTo(-Hideouts.TILT);
            } else {
                assertThat(Math.abs(hideout.tilt())).isPositive().isLessThanOrEqualTo(Hideouts.TILT);
            }
            kinds.add(hideout.kind());
            previous = hideout.centre();
        }
        assertThat(kinds).containsExactlyInAnyOrder(Hideouts.Kind.values());
    }

    @Test
    void neverTwiceInARowAndAboutOneInThree() {
        SplittableRandom random = new SplittableRandom(4);
        boolean previous = false;
        int hidden = 0;
        int count = 30_000;
        for (int i = 0; i < count; i++) {
            boolean now = Hideouts.chooses(random, previous);
            assertThat(previous && now).isFalse();
            hidden += now ? 1 : 0;
            previous = now;
        }
        // 1/3 of the appearances that follow a normal one: 1/4 of all.
        assertThat((double) hidden / count).isBetween(0.22, 0.28);
    }

    @Test
    void farFromThePreviousPlaceWhenPossible() {
        SplittableRandom random = new SplittableRandom(8);
        Spots.Spot previous = new Spots.Spot(200, 900);
        for (int i = 0; i < 200; i++) {
            Hideouts.Hideout hideout = Hideouts.next(random, WIDTH, HEIGHT, 410, MENU, previous);
            assertThat(hideout.centre().distanceTo(previous)).isGreaterThanOrEqualTo(Spots.minDistance(WIDTH, HEIGHT));
        }
    }

    @Test
    void normalPlacesKeepClearOfTheMenu() {
        SplittableRandom random = new SplittableRandom(2);
        Spots.Spot previous = null;
        for (int i = 0; i < 2000; i++) {
            Spots.Spot spot = Spots.next(random, WIDTH, HEIGHT, 250, previous, MENU);
            assertThat(new Hideouts.Box(spot.x() - 250, spot.y() - 250, 500, 500).intersects(MENU)).isFalse();
            previous = spot;
        }
    }
}
