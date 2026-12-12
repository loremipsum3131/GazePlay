package net.gazeplay.games.gazerace.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RaceTest {

    private static final double WIDTH = 1280;
    private static final double HEIGHT = 800;

    /**
     * Centre of a player kept between the two lanes of the cars (horizontal: y 375 to 450; vertical: x 615 to
     * 690), where no car can come; cones can.
     */
    private static void keepSafe(Race race) {
        if (race.horizontal()) {
            race.pointAt(362.5, 412.5);
        } else {
            race.pointAt(652.5, 362.5);
        }
    }

    private static Race race(boolean horizontal) {
        return new Race(horizontal, WIDTH, HEIGHT, new SplittableRandom(7));
    }

    @Test
    void theRoadOfTheV1() {
        Race race = race(true);
        assertThat(race.player().x()).isEqualTo(300);
        assertThat(race.player().width()).isEqualTo(125);
        assertThat(race.health()).isEqualTo(3);
        // 5 steps of 300 pixels fit in 1280, three times.
        assertThat(race.topLanes()).hasSize(15);
        assertThat(race.bottomLanes().get(1).x()).isEqualTo(300);
        assertThat(race.bottomLanes().get(1).y()).isEqualTo(600);
        assertThat(race.walls()).hasSize(6).filteredOn(Body::shown).hasSize(2);
        assertThat(race.divider().y()).isEqualTo(375);

        Race vertical = race(false);
        assertThat(vertical.player().width()).isEqualTo(75);
        assertThat(vertical.topLanes().get(2).y()).isEqualTo(200);
        assertThat(vertical.walls()).filteredOn(Body::shown).extracting(Body::width).containsExactly(50.0, 50.0);
    }

    @Test
    void thePlayerDrivesSevenPixelsPerFrameTowardsThePointLookedAt() {
        Race race = race(true);
        race.pointAt(362.5 + 300, 337.5 + 400);

        race.frame();

        assertThat(race.player().x()).isCloseTo(300 + 7 * 0.6, within(1e-9));
        assertThat(race.player().y()).isCloseTo(300 + 7 * 0.8, within(1e-9));
    }

    @Test
    void theWallsStopThePlayer() {
        Race race = race(true);
        race.pointAt(362.5, -1000);
        for (int i = 0; i < 100; i++) {
            race.frame();
        }
        assertThat(race.player().y()).isGreaterThanOrEqualTo(50).isLessThan(57);
        assertThat(race.player().x()).isCloseTo(300, within(1e-9));
    }

    @Test
    void aGoalEveryThreeSecondsAndTheRoadGoesFaster() {
        Race race = race(true);
        keepSafe(race);
        int goals = 0;
        for (int i = 0; i < 180; i++) {
            goals += race.frame();
        }
        assertThat(goals).isZero();
        assertThat(race.speed()).isCloseTo(5.4, within(1e-9));
        assertThat(race.frame()).isEqualTo(1);
        assertThat(race.speed()).isCloseTo(5.6, within(1e-9));
        // The score shown follows 10 frames later.
        for (int i = 0; i < 9; i++) {
            race.frame();
        }
        assertThat(race.shownScore()).isZero();
        race.frame();
        assertThat(race.shownScore()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void carsComeOutsideTheAreaAndTheConesEveryTwelveSeconds(boolean horizontal) {
        Race race = race(horizontal);
        keepSafe(race);
        for (int i = 0; i < 30; i++) {
            race.frame();
        }
        assertThat(race.cars()).isEmpty();
        race.frame();
        assertThat(race.cars()).hasSizeBetween(2, 3).allSatisfy(car -> {
            boolean outside = car.x() > WIDTH || car.x() + car.width() < 0 || car.y() > HEIGHT
                || car.y() + car.height() < 0;
            assertThat(outside).isTrue();
        });
        for (int i = 31; i < 720; i++) {
            race.frame();
        }
        assertThat(race.cones()).isEmpty();
        race.frame();
        assertThat(race.cones()).hasSize(1);
        Stripe cone = race.cones().getFirst();
        if (horizontal) {
            assertThat(cone.x()).isEqualTo(WIDTH + 500);
            assertThat(cone.rightConeX()).isEqualTo(WIDTH + 750);
        } else {
            assertThat(cone.y()).isEqualTo(-500);
            assertThat(cone.rightConeY()).isEqualTo(-250);
        }
    }

    @Test
    void aCarCostsALifeAndTheBlinkingPlayerIsInvincibleForAboutFourSeconds() {
        Race race = race(true);
        race.pointAt(1000, 337.5);
        Car car = race.addCar(310, 300, Car.Direction.LEFT);

        race.frame();

        assertThat(race.health()).isEqualTo(2);
        assertThat(race.hits()).isEqualTo(1);
        assertThat(race.invincible()).isTrue();
        assertThat(race.cars()).doesNotContain(car);
        assertThat(race.flashes()).singleElement().satisfies(flash -> {
            assertThat(flash.x()).isEqualTo(310);
            assertThat(flash.player()).isFalse();
        });
        // Drives through the car.
        assertThat(race.player().x()).isEqualTo(307);
        // Blinks: hidden from the 21st frame after the hit, shown from the 41st.
        frames(race, 20);
        assertThat(race.playerVisible()).isTrue();
        frames(race, 1);
        assertThat(race.playerVisible()).isFalse();
        frames(race, 20);
        assertThat(race.playerVisible()).isTrue();
        assertThat(race.flashes()).hasSize(1);
        frames(race, 20);
        assertThat(race.flashes()).isEmpty();
        frames(race, 241 - 61);
        assertThat(race.invincible()).isTrue();
        frames(race, 1);
        assertThat(race.invincible()).isFalse();
        assertThat(race.playerVisible()).isTrue();
    }

    @Test
    void aHitSlowsTheRoadDown() {
        Race race = race(true);
        keepSafe(race);
        frames(race, 290);
        assertThat(race.speed()).isGreaterThan(5);
        race.pointAt(1000, 412.5);
        race.addCar(race.player().x() + 10, race.player().y(), Car.Direction.LEFT);

        race.frame();

        assertThat(race.speed()).isEqualTo(Race.START_SPEED);
    }

    @Test
    void aConeCostsALifeWithoutBreaking() {
        Race race = race(true);
        keepSafe(race);
        frames(race, 721);
        Stripe cone = race.cones().getFirst();
        int before = race.health();
        // The player drives into the cone line in the middle of the road.
        race.pointAt(1000, 412.5);
        for (int i = 0; i < 400 && race.health() == before; i++) {
            race.frame();
        }
        assertThat(race.health()).isLessThan(before);
        assertThat(race.cones()).contains(cone);
    }

    @Test
    void theThirdHitEndsTheRace() {
        Race race = race(true);
        race.pointAt(1000, 412.5);
        for (int life = 3; life > 0; life--) {
            race.addCar(race.player().x() + 10, race.player().y(), Car.Direction.LEFT);
            race.frame();
            assertThat(race.health()).isEqualTo(life - 1);
            if (life > 1) {
                while (race.invincible()) {
                    race.frame();
                }
            }
        }
        assertThat(race.playerOnRoad()).isFalse();
        assertThat(race.playerVisible()).isFalse();
        assertThat(race.flashes()).anyMatch(Flash::player);
        frames(race, 60);
        assertThat(race.over()).isFalse();
        race.frame();
        assertThat(race.over()).isTrue();
        assertThat(race.frame()).isZero();
    }

    private static void frames(Race race, int count) {
        for (int i = 0; i < count; i++) {
            race.frame();
        }
    }
}
