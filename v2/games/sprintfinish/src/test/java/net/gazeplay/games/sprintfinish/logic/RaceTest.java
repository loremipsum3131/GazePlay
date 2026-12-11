package net.gazeplay.games.sprintfinish.logic;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RaceTest {

    private static final double W = 1280;
    private static final double H = 800;
    private static final long FRAME = 16_666_667L;
    private static final Duration FIXATION = Duration.ofMillis(400);
    /** v1 countdown: 3 "seconds" of 62 frames. */
    private static final int COUNTDOWN_FRAMES = 186;

    private final Outcomes outcomes = new Outcomes();
    private final KeyLatch latch = new KeyLatch();
    private long now;

    private Race build(int level, boolean pointerCat) {
        now = 0;
        return Courses.build(level, W, H, pointerCat, FIXATION, latch, outcomes, now);
    }

    private void frames(Race race, int count) {
        for (int i = 0; i < count; i++) {
            now += FRAME;
            race.frame(now);
        }
    }

    private void startRace(Race race) {
        frames(race, COUNTDOWN_FRAMES);
        assertThat(race.started()).isTrue();
    }

    @Test
    void nothingButTheWallsMovesDuringTheCountdownOf186Frames() {
        Race race = build(1, false);
        race.catKeyPressed(Direction.RIGHT);
        double dogX = race.dogs().get(0).box().x();

        frames(race, COUNTDOWN_FRAMES - 1);
        assertThat(race.started()).isFalse();
        frames(race, 1);
        assertThat(race.started()).isTrue();
        assertThat(race.cat().x()).isEqualTo(100);
        assertThat(race.dogs().get(0).box().x()).isEqualTo(dogX);

        frames(race, 1);
        assertThat(race.cat().x()).isCloseTo(100.6, within(1e-9));
        assertThat(race.dogs().get(0).box().x()).isLessThan(dogX);
    }

    @Test
    void theCatAcceleratesWithTheArrowKeysAndStopsWhenReleased() {
        Race race = build(1, false);
        freezeDogs(race);
        startRace(race);
        race.catKeyPressed(Direction.DOWN);
        frames(race, 2);
        assertThat(race.cat().y()).isCloseTo(100 + 0.6 + 1.2, within(1e-9));
        frames(race, 30);
        double y = race.cat().y();
        frames(race, 1);
        // Top speed: 10.2 px per frame (the last increment of 0.6 goes past 10, as in v1).
        assertThat(race.cat().y() - y).isCloseTo(10.2, within(1e-9));

        race.catKeyReleased(Direction.DOWN);
        y = race.cat().y();
        frames(race, 5);
        assertThat(race.cat().y()).isEqualTo(y);
    }

    @Test
    void releasingAKeyDoesNotStopTheOppositeKeyThatTookOver() {
        Race race = build(1, false);
        freezeDogs(race);
        startRace(race);
        race.catKeyPressed(Direction.UP);
        race.catKeyPressed(Direction.DOWN);
        race.catKeyReleased(Direction.UP);
        double y = race.cat().y();
        frames(race, 3);
        assertThat(race.cat().y()).isGreaterThan(y);
    }

    @Test
    void theBordersStopTheCat() {
        Race race = build(1, false);
        freezeDogs(race);
        startRace(race);
        race.catKeyPressed(Direction.LEFT);
        race.catKeyPressed(Direction.UP);
        frames(race, 100);
        // Blocked once a step of the full speed (10) would enter the 50 px border.
        assertThat(race.cat().x()).isBetween(50.0, 60.0);
        assertThat(race.cat().y()).isBetween(50.0, 60.0);
        assertThat(outcomes.losses).isZero();
    }

    @Test
    void aDogThatReachesTheCatRestartsTheLevel() {
        Race race = build(1, false);
        startRace(race);
        for (int i = 0; i < 1000 && !race.lost(); i++) {
            frames(race, 1);
        }
        assertThat(race.lost()).isTrue();
        assertThat(race.ended()).isTrue();
        assertThat(outcomes.losses).isEqualTo(1);
        assertThat(outcomes.wins).isZero();

        // A lost level is dead.
        double dogX = race.dogs().get(0).box().x();
        frames(race, 10);
        assertThat(race.dogs().get(0).box().x()).isEqualTo(dogX);
        assertThat(outcomes.losses).isEqualTo(1);
    }

    @Test
    void aDogStopsWhileLookedAt() {
        Race race = build(1, false);
        startRace(race);
        Dog dog = race.dogs().get(0);
        race.lookAtDog(dog, Look.ENTERED);
        double x = dog.box().x();
        frames(race, 20);
        assertThat(dog.box().x()).isEqualTo(x);
        race.lookAtDog(dog, Look.EXITED);
        frames(race, 1);
        assertThat(dog.box().x()).isLessThan(x);
    }

    @Test
    void theCatFollowsThePointerToItsBowlAndWinsOnce() {
        Race race = build(1, true);
        startRace(race);
        // The helper holds the only dog (key A).
        race.helperKeyPressed(HelperKey.STOP_DOG, now);
        race.pointerMoved(race.bowl().x() + 60, race.bowl().y() + 40);
        for (int i = 0; i < 1000 && !race.ended(); i++) {
            frames(race, 1);
        }
        assertThat(outcomes.wins).isEqualTo(1);
        assertThat(outcomes.losses).isZero();
        assertThat(race.ended()).isTrue();
        assertThat(race.lost()).isFalse();

        double catX = race.cat().x();
        frames(race, 20);
        assertThat(race.cat().x()).isEqualTo(catX);
        assertThat(outcomes.wins).isEqualTo(1);
    }

    @Test
    void thePointerCatRunsToTheTopLeftCornerUntilThePointerMoves() {
        Race race = build(1, true);
        startRace(race);
        frames(race, 1);
        assertThat(race.cat().x()).isLessThan(100);
        assertThat(race.cat().y()).isLessThan(100);
        // The arrow keys do nothing to this cat.
        race.catKeyPressed(Direction.RIGHT);
        frames(race, 30);
        assertThat(race.cat().x()).isLessThan(100);
    }

    @Test
    void lookingAtASwitchChargesItAndOpensItsDoorsThenClosesThemTheNextTime() {
        Race race = build(4, false);
        freezeDogs(race);
        Switch target = race.switches().get(0);
        double doorX = target.doors().get(0).x();

        // Ignored during the countdown.
        race.lookAtSwitch(target, Look.ENTERED, now);
        assertThat(target.gaugeShown()).isFalse();
        startRace(race);

        race.lookAtSwitch(target, Look.ENTERED, now);
        assertThat(target.gaugeShown()).isTrue();
        assertThat(race.dogs().get(0).speed()).isCloseTo(3.5 * 0.7, within(1e-9));
        frames(race, 12);
        assertThat(target.progress()).isBetween(0.4, 0.6);
        assertThat(target.activated()).isFalse();
        frames(race, 13);
        assertThat(target.activated()).isTrue();
        assertThat(target.doors().get(0).x()).isEqualTo(doorX + W + 500);
        // The gauge stays full while looked at (cat moved with the keys).
        assertThat(target.gaugeShown()).isTrue();
        assertThat(target.progress()).isEqualTo(1);

        race.lookAtSwitch(target, Look.EXITED, now);
        assertThat(target.gaugeShown()).isFalse();
        assertThat(race.dogs().get(0).speed()).isCloseTo(3.5, within(1e-9));

        race.lookAtSwitch(target, Look.ENTERED, now);
        frames(race, 25);
        assertThat(target.activated()).isFalse();
        assertThat(target.doors().get(0).x()).isCloseTo(doorX, within(1e-9));
    }

    @Test
    void aShortLookAtASwitchDoesNothing() {
        Race race = build(4, false);
        freezeDogs(race);
        startRace(race);
        Switch target = race.switches().get(0);
        race.lookAtSwitch(target, Look.ENTERED, now);
        frames(race, 10);
        race.lookAtSwitch(target, Look.EXITED, now);
        frames(race, 30);
        assertThat(target.activated()).isFalse();
        assertThat(target.progress()).isZero();
    }

    @Test
    void aDoorClosingOnTheCatLosesAndOnADogSendsItBack() {
        Race race = build(5, false);
        freezeDogs(race);
        startRace(race);
        Switch target = race.switches().get(0);
        charge(race, target);
        assertThat(target.activated()).isTrue();

        Dog dog = race.dogs().get(0);
        dog.box().moveTo(W / 2 - 20, 300);
        charge(race, target);
        assertThat(target.activated()).isFalse();
        assertThat(dog.box().x()).isEqualTo(200);
        assertThat(dog.box().y()).isEqualTo(600);
        assertThat(outcomes.losses).isZero();

        charge(race, target);
        race.placeCat(W / 2 - 20, 300);
        charge(race, target);
        assertThat(outcomes.losses).isEqualTo(1);
        assertThat(race.lost()).isTrue();
    }

    @Test
    void theHelperKeysActOnTheNearestElementOneAtATime() {
        Race race = build(17, true);
        startRace(race);
        Switch near = race.switches().get(1);
        Switch far = race.switches().get(0);
        assertThat(race.cat().distanceTo(near.button())).isLessThan(race.cat().distanceTo(far.button()));

        race.helperKeyPressed(HelperKey.STOP_DOG, now);
        // Z is ignored while A is held.
        race.helperKeyPressed(HelperKey.SWITCH, now);
        assertThat(near.gaugeShown()).isFalse();
        assertThat(race.dogs().stream().filter(dog -> !dog.canMove()).count()).isEqualTo(1);

        race.helperKeyReleased(HelperKey.STOP_DOG);
        assertThat(race.dogs()).allMatch(Dog::canMove);

        race.helperKeyPressed(HelperKey.SWITCH, now);
        assertThat(near.gaugeShown()).isTrue();
        assertThat(far.gaugeShown()).isFalse();
        frames(race, 25);
        // Cat following the pointer: the gauge hides and the dogs get their speed back as soon as it is full.
        assertThat(near.activated()).isTrue();
        assertThat(near.gaugeShown()).isFalse();
        assertThat(race.dogs().get(0).speed()).isCloseTo(3.5, within(1e-9));
        race.helperKeyReleased(HelperKey.SWITCH);
        assertThat(race.dogs().get(0).speed()).isCloseTo(3.5, within(1e-9));

        race.helperKeyPressed(HelperKey.STOP_WALL, now);
        assertThat(race.movingWalls().get(0).canMove()).isFalse();
        race.helperKeyReleased(HelperKey.STOP_WALL);
        assertThat(race.movingWalls().get(0).canMove()).isTrue();
    }

    @Test
    void releasingZStopsACharge() {
        Race race = build(4, true);
        startRace(race);
        Switch target = race.switches().get(0);
        race.helperKeyPressed(HelperKey.SWITCH, now);
        frames(race, 5);
        race.helperKeyReleased(HelperKey.SWITCH);
        assertThat(target.gaugeShown()).isFalse();
        frames(race, 40);
        assertThat(target.activated()).isFalse();
    }

    @Test
    void theHelperLatchOutlivesTheLevel() {
        Race first = build(1, true);
        startRace(first);
        first.helperKeyPressed(HelperKey.STOP_DOG, now);
        Race second = build(1, true);
        startRace(second);
        second.helperKeyPressed(HelperKey.STOP_DOG, now);
        assertThat(second.dogs().get(0).canMove()).isTrue();
        second.helperKeyReleased(HelperKey.STOP_DOG);
        second.helperKeyPressed(HelperKey.STOP_DOG, now);
        assertThat(second.dogs().get(0).canMove()).isFalse();
    }

    @Test
    void helperKeysAreIgnoredWhenTheCatFollowsTheKeys() {
        Race race = build(1, false);
        startRace(race);
        race.helperKeyPressed(HelperKey.STOP_DOG, now);
        assertThat(race.dogs().get(0).canMove()).isTrue();
    }

    @Test
    void movingWallsStepEvery16MsFromTheStartAndBounce() {
        Race race = build(13, false);
        MovingWall wall = race.movingWalls().get(0);
        race.frame(15_000_000L);
        assertThat(wall.box().y()).isEqualTo(50);
        race.frame(16_000_000L);
        assertThat(wall.box().y()).isEqualTo(55);
        race.frame(50_000_000L);
        assertThat(wall.box().y()).isEqualTo(65);

        double lowest = 0;
        double highest = Double.MAX_VALUE;
        double previous = wall.box().y();
        boolean wentBack = false;
        for (long t = 64_000_000L; t < 4_500_000_000L; t += 16_000_000L) {
            race.frame(t);
            lowest = Math.max(lowest, wall.box().y());
            highest = Math.min(highest, wall.box().y());
            wentBack |= wall.box().y() < previous;
            previous = wall.box().y();
        }
        assertThat(race.lost()).isFalse();
        assertThat(wentBack).isTrue();
        // v1 bounds: down to y + height >= 750 (plus the step that turns), up to y <= 50 (likewise).
        assertThat(lowest).isEqualTo(555);
        assertThat(highest).isEqualTo(45);
    }

    @Test
    void aMovingWallTouchingTheCatLosesAndTouchingADogSendsItBack() {
        Race race = build(13, false);
        Dog dog = race.dogs().get(0);
        dog.box().moveTo(W / 2 - 20, 300);
        long t = 0;
        for (int i = 0; i < 100 && dog.box().x() == W / 2 - 20; i++) {
            t += 16_000_000L;
            race.frame(t);
        }
        assertThat(dog.box().x()).isEqualTo(W - 300);
        assertThat(dog.box().y()).isEqualTo(H - 500);
        assertThat(outcomes.losses).isZero();

        race.placeCat(W / 2 - 20, 500);
        for (int i = 0; i < 200 && !race.lost(); i++) {
            t += 16_000_000L;
            race.frame(t);
        }
        assertThat(race.lost()).isTrue();
        assertThat(outcomes.losses).isEqualTo(1);
    }

    @Test
    void lookingAtAMovingWallHoldsItInBlueAndAnyLookAfterTheEndStopsIt() {
        Race race = build(13, false);
        startRace(race);
        MovingWall wall = race.movingWalls().get(0);
        race.lookAtWall(wall, Look.ENTERED);
        double y = wall.box().y();
        frames(race, 5);
        assertThat(wall.box().y()).isEqualTo(y);
        assertThat(wall.red()).isFalse();
        race.lookAtWall(wall, Look.EXITED);
        frames(race, 2);
        assertThat(wall.box().y()).isNotEqualTo(y);
        assertThat(wall.red()).isTrue();
    }

    @Test
    void afterAWinTheWallsKeepMovingUntilLookedAt() {
        Race race = build(13, true);
        startRace(race);
        // The cat jumps next to its bowl and wins.
        race.placeCat(race.bowl().x() - 130, race.bowl().y());
        race.pointerMoved(race.bowl().x() + 60, race.bowl().y() + 40);
        for (int i = 0; i < 50 && !race.ended(); i++) {
            frames(race, 1);
        }
        assertThat(outcomes.wins).isEqualTo(1);
        MovingWall wall = race.movingWalls().get(0);
        double y = wall.box().y();
        frames(race, 3);
        assertThat(wall.box().y()).isNotEqualTo(y);
        race.lookAtWall(wall, Look.MOVED);
        y = wall.box().y();
        frames(race, 3);
        assertThat(wall.box().y()).isEqualTo(y);
        assertThat(wall.running()).isFalse();
    }

    private void charge(Race race, Switch target) {
        race.lookAtSwitch(target, Look.ENTERED, now);
        frames(race, 25);
        race.lookAtSwitch(target, Look.EXITED, now);
    }

    private static void freezeDogs(Race race) {
        for (Dog dog : race.dogs()) {
            race.lookAtDog(dog, Look.ENTERED);
        }
    }

    private static final class Outcomes implements Race.Listener {
        int wins;
        int losses;

        @Override
        public void won() {
            wins++;
        }

        @Override
        public void lost() {
            losses++;
        }
    }
}
