package net.gazeplay.games.trainswitches.logic;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class LevelTest {

    @ParameterizedTest
    @ValueSource(ints = {3, 8, 13})
    void eachLevelHasItsNumberOfStationsOfDistinctColours(int stations) {
        Level level = Level.of(stations);
        assertThat(level.stations()).isEqualTo(stations);
        assertThat(level.stationList()).hasSize(stations);
        assertThat(new HashSet<>(level.colors())).hasSize(stations);
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 8, 13})
    void everySectionEndsAtASwitchOrAStationAndStartsAtTheCaveOrASwitch(int stations) {
        Level level = Level.of(stations);
        Set<Level.Point> switches = new HashSet<>();
        level.switches().forEach(s -> switches.add(s.at()));
        Set<Level.Point> stationPoints = new HashSet<>();
        level.stationList().forEach(s -> stationPoints.add(s.at()));
        assertThat(level.sections().get(0).points().get(0)).isEqualTo(level.cave());
        for (Level.Section section : level.sections()) {
            assertThat(switches.contains(section.end()) || stationPoints.contains(section.end()))
                .as("end of %s", section).isTrue();
            assertThat(section.seconds()).isPositive();
        }
        for (Level.Switch s : level.switches()) {
            assertThat(s.curves()).hasSize(2);
            assertThat(s.outputs()).hasSize(2);
            for (int output : s.outputs()) {
                assertThat(level.sections().get(output).points().get(0)).isEqualTo(s.at());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 8, 13})
    void everyStationCanBeReachedFromTheCave(int stations) {
        Level level = Level.of(stations);
        Set<Level.Point> reached = new HashSet<>();
        walk(level, 0, reached);
        for (Level.Station station : level.stationList()) {
            assertThat(reached).as("station %s", station).contains(station.at());
        }
    }

    private static void walk(Level level, int section, Set<Level.Point> reached) {
        Level.Point end = level.sections().get(section).end();
        if (!reached.add(end)) {
            return;
        }
        level.switches().stream().filter(s -> s.at().equals(end))
            .forEach(s -> s.outputs().forEach(output -> walk(level, output, reached)));
    }

    @Test
    void level3IsTheV1Network() {
        Level level = Level.of(3);
        assertThat(level.width()).isEqualTo(5);
        assertThat(level.height()).isEqualTo(3);
        assertThat(level.trainHeading()).isEqualTo(Direction.RIGHT);
        assertThat(level.sections().get(0).points())
            .containsExactly(new Level.Point(0, 0), new Level.Point(4, 0), new Level.Point(4, 1));
        assertThat(level.sections().get(0).seconds()).isEqualTo(5);
        Level.Switch first = level.switches().get(0);
        assertThat(first.at()).isEqualTo(new Level.Point(4, 1));
        assertThat(first.curves()).containsExactly(new Level.Curve(Direction.UP, Direction.DOWN),
            new Level.Curve(Direction.UP, Direction.LEFT));
        assertThat(level.sections().get(first.outputs().get(1)).seconds()).isEqualTo(4);
        assertThat(level.colors()).containsExactly(TrainColor.LIGHTBLUE, TrainColor.WHITE, TrainColor.YELLOW);
    }

    @Test
    void otherNumbersGiveLevel3AsInV1() {
        assertThat(Level.of(5).stations()).isEqualTo(3);
    }

    @Test
    void levelSizesAreThoseOfV1() {
        assertThat(List.of(Level.of(8).width(), Level.of(8).height(), Level.of(13).width(), Level.of(13).height()))
            .containsExactly(7, 5, 7, 5);
        assertThat(Level.of(8).switches()).hasSize(7);
        assertThat(Level.of(13).switches()).hasSize(12);
        assertThat(Level.of(8).cave()).isEqualTo(new Level.Point(6, 4));
        assertThat(Level.of(13).cave()).isEqualTo(new Level.Point(0, 2));
    }
}
