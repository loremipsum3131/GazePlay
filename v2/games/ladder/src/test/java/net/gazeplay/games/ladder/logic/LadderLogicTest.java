package net.gazeplay.games.ladder.logic;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class LadderLogicTest {

    @Test
    void fiveUprightsOfTenSegmentsAndThreeRungsPerGap() {
        LadderMap map = LadderMap.generate(RandomGenerator.of("L64X128MixRandom"));
        assertThat(map.uprights()).hasSize(50);
        assertThat(map.uprights().getFirst()).isEqualTo(new LadderMap.Segment(0, 0, 0, 1));
        assertThat(map.uprights().get(10)).isEqualTo(new LadderMap.Segment(1, 0, 1, 1));
        assertThat(map.rungs()).hasSize(12);
        for (int i = 0; i < map.rungs().size(); i++) {
            LadderMap.Segment rung = map.rungs().get(i);
            int gap = i / 3;
            int j = i % 3;
            assertThat(rung.x1()).isEqualTo(gap);
            assertThat(rung.x2()).isEqualTo(gap + 1);
            assertThat(rung.y1()).isBetween(3 * j + 1, 3 * j + 3);
            assertThat(rung.y2()).isBetween(3 * j + 1, 3 * j + 3);
        }
    }

    @Test
    void noPointJoinsTwoRungs() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (int game = 0; game < 500; game++) {
            Set<List<Integer>> ends = new HashSet<>();
            for (LadderMap.Segment rung : LadderMap.generate(random).rungs()) {
                assertThat(ends.add(List.of(rung.x1(), rung.y1()))).isTrue();
                assertThat(ends.add(List.of(rung.x2(), rung.y2()))).isTrue();
            }
        }
    }

    @Test
    void everyPathReachesTheBottomUnderItsOwnPicture() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        for (int game = 0; game < 500; game++) {
            LadderMap map = LadderMap.generate(random);
            Set<Integer> arrivals = new HashSet<>();
            for (int column = 0; column < LadderMap.COLUMNS; column++) {
                List<LadderMap.Move> path = map.path(column);
                assertThat(path.getFirst()).isEqualTo(new LadderMap.Move(new LadderMap.Segment(column, 0, column, 1),
                    true));
                LadderMap.Move last = path.getLast();
                assertThat(last.toY()).isEqualTo(LadderMap.LEVELS);
                arrivals.add(last.toX());
                // Each move starts where the previous one ended, every rung met is taken.
                for (int i = 1; i < path.size(); i++) {
                    LadderMap.Move move = path.get(i);
                    LadderMap.Segment segment = move.segment();
                    int fromX = move.forward() ? segment.x1() : segment.x2();
                    int fromY = move.forward() ? segment.y1() : segment.y2();
                    assertThat(fromX).isEqualTo(path.get(i - 1).toX());
                    assertThat(fromY).isEqualTo(path.get(i - 1).toY());
                    if (map.uprights().contains(path.get(i - 1).segment())) {
                        boolean rungHere = map.rungs().stream().anyMatch(rung ->
                            (rung.x1() == fromX && rung.y1() == fromY) || (rung.x2() == fromX && rung.y2() == fromY));
                        assertThat(map.rungs().contains(segment)).isEqualTo(rungHere);
                    }
                }
            }
            assertThat(arrivals).hasSize(LadderMap.COLUMNS);
        }
    }

    @Test
    void aRungIsTakenBackwardsFromItsRightEnd() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        boolean seen = false;
        for (int game = 0; game < 50 && !seen; game++) {
            LadderMap map = LadderMap.generate(random);
            for (int column = 0; column < LadderMap.COLUMNS; column++) {
                for (LadderMap.Move move : map.path(column)) {
                    if (!move.forward()) {
                        seen = true;
                        assertThat(move.toX()).isEqualTo(move.segment().x1());
                    }
                }
            }
        }
        assertThat(seen).isTrue();
    }

    @Test
    void onlyFiveColumns() {
        LadderMap map = LadderMap.generate(RandomGenerator.of("L64X128MixRandom"));
        assertThatThrownBy(() -> map.path(5)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void v1Layout() {
        LadderLayout layout = new LadderLayout(1000, 500);
        assertThat(layout.x(0)).isEqualTo(150);
        assertThat(layout.x(4)).isCloseTo(850, within(1e-9));
        assertThat(layout.y(0)).isEqualTo(100);
        assertThat(layout.y(10)).isCloseTo(400, within(1e-9));
        assertThat(layout.buttonRadius()).isCloseTo(100 / 3.0, within(1e-9));
        assertThat(layout.buttonX(1)).isCloseTo(325 - 100 / 3.0, within(1e-9));
        assertThat(layout.buttonY()).isCloseTo(100 / 3.0, within(1e-9));
        assertThat(layout.pictureSize()).isEqualTo(62.5);
        assertThat(layout.pictureX(0)).isEqualTo(150 - 31.25);
        assertThat(layout.pictureY()).isEqualTo(400);
        assertThat(layout.playerSize()).isEqualTo(50);
        assertThat(layout.playerX(0)).isEqualTo(125);
        assertThat(layout.playerY(0)).isEqualTo(75);
    }
}
