package net.gazeplay.games.sprintfinish.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CoursesTest {

    private static final double W = 1920;
    private static final double H = 1080;

    private static Race build(int level) {
        return Courses.build(level, W, H, false, Duration.ofSeconds(2), new KeyLatch(), new Race.Listener() {
            @Override
            public void won() {
            }

            @Override
            public void lost() {
            }
        }, 0);
    }

    @Test
    void theLevelsHaveTheV1Elements() {
        // dogs, switches, doors, walls, moving walls (v1 SprintFinish.setLevel)
        int[][] expected = {
            {1, 0, 0, 0, 0}, {2, 0, 0, 0, 0}, {2, 0, 0, 0, 0}, {2, 1, 4, 0, 0}, {2, 1, 1, 0, 0},
            {2, 2, 5, 0, 0}, {2, 1, 1, 0, 0}, {2, 2, 5, 0, 0}, {2, 0, 0, 2, 0}, {2, 0, 0, 2, 0},
            {2, 2, 5, 2, 0}, {2, 2, 5, 2, 0}, {1, 0, 0, 0, 1}, {1, 0, 0, 0, 2}, {1, 0, 0, 0, 4},
            {2, 1, 4, 0, 4}, {2, 2, 8, 0, 1},
        };
        for (int level = 1; level <= Courses.LEVELS; level++) {
            Race race = build(level);
            int doors = race.switches().stream().mapToInt(each -> each.doors().size()).sum();
            assertThat(new int[] {race.dogs().size(), race.switches().size(), doors, race.walls().size(),
                race.movingWalls().size()}).as("level " + level).containsExactly(expected[level - 1]);
            assertThat(race.borders()).hasSize(4);
        }
    }

    @Test
    void levelOneIsLaidOutAsInV1() {
        Race race = build(1);
        assertThat(race.cat().x()).isEqualTo(100);
        assertThat(race.cat().y()).isEqualTo(100);
        assertThat(race.cat().width()).isEqualTo(125);
        Box dog = race.dogs().get(0).box();
        assertThat(new double[] {dog.x(), dog.y()}).containsExactly(900, H - 500);
        assertThat(race.dogs().get(0).speed()).isEqualTo(3.5);
        assertThat(new double[] {race.bowl().x(), race.bowl().y(), race.bowl().width(), race.bowl().height()})
            .containsExactly(W - 300, H - 200, 120, 80);
    }

    @Test
    void levelThreeHasFasterDogs() {
        assertThat(build(3).dogs()).allMatch(dog -> dog.speed() == 5.5);
    }

    @Test
    void theDoorsSurroundTheBowl() {
        Race race = build(4);
        Box bowl = race.bowl();
        List<Box> doors = race.switches().get(0).doors();
        // v1 order: up, left, right, down.
        assertThat(new double[] {doors.get(0).x(), doors.get(0).y(), doors.get(0).width(), doors.get(0).height()})
            .containsExactly(bowl.x() - 100, bowl.y() - 75, 320, 50);
        assertThat(new double[] {doors.get(1).x(), doors.get(1).y(), doors.get(1).width(), doors.get(1).height()})
            .containsExactly(bowl.x() - 100, bowl.y() - 25, 50, 130);
        assertThat(new double[] {doors.get(2).x(), doors.get(2).y(), doors.get(2).width(), doors.get(2).height()})
            .containsExactly(bowl.x() + 170, bowl.y() - 25, 50, 130);
        assertThat(new double[] {doors.get(3).x(), doors.get(3).y(), doors.get(3).width(), doors.get(3).height()})
            .containsExactly(bowl.x() - 100, bowl.y() + 105, 320, 50);
        for (Box door : doors) {
            assertThat(door.overlaps(bowl)).isFalse();
        }
    }

    @Test
    void theCatStartsClearOfEveryObstacle() {
        for (int level = 1; level <= Courses.LEVELS; level++) {
            Race race = build(level);
            List<Box> others = new ArrayList<>();
            others.add(race.bowl());
            race.dogs().forEach(dog -> others.add(dog.box()));
            race.switches().forEach(each -> {
                others.add(each.button());
                others.addAll(each.doors());
            });
            others.addAll(race.walls());
            race.movingWalls().forEach(wall -> others.add(wall.box()));
            others.addAll(race.borders());
            for (Box other : others) {
                assertThat(race.cat().overlaps(other)).as("level " + level + ": " + other).isFalse();
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 18, -3})
    void levelsOutOfRangeGoBackToTheFirst(int level) {
        Race race = build(level);
        assertThat(race.cat().x()).isEqualTo(100);
        assertThat(race.dogs()).hasSize(1);
    }

    @Test
    void theRoundStatisticsComeEverySixLevels() {
        assertThat(Courses.roundEndsBefore(6)).isTrue();
        assertThat(Courses.roundEndsBefore(12)).isTrue();
        assertThat(Courses.roundEndsBefore(18)).isTrue();
        assertThat(Courses.roundEndsBefore(5)).isFalse();
        assertThat(Courses.roundEndsBefore(17)).isFalse();
    }
}
