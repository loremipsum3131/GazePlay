package net.gazeplay.games.dottodot.logic;

import org.junit.jupiter.api.Test;

import java.util.random.RandomGenerator;

import static net.gazeplay.games.dottodot.logic.DotRules.Result.CLOSED;
import static net.gazeplay.games.dottodot.logic.DotRules.Result.FAIL;
import static net.gazeplay.games.dottodot.logic.DotRules.Result.FIRST_AGAIN;
import static net.gazeplay.games.dottodot.logic.DotRules.Result.IGNORED;
import static net.gazeplay.games.dottodot.logic.DotRules.Result.LINE;
import static org.assertj.core.api.Assertions.assertThat;

class DotRulesTest {

    @Test
    void dotsInOrderThenTheFirstCloseTheFigure() {
        DotRules rules = new DotRules(false);
        rules.newFigure(3);
        assertThat(rules.select(1)).isEqualTo(FIRST_AGAIN);
        assertThat(rules.select(3)).isEqualTo(FAIL);
        assertThat(rules.select(2)).isEqualTo(LINE);
        assertThat(rules.select(2)).isEqualTo(FAIL);
        assertThat(rules.select(1)).isEqualTo(FAIL);
        assertThat(rules.select(3)).isEqualTo(LINE);
        assertThat(rules.fails()).isEqualTo(3);
        assertThat(rules.select(1)).isEqualTo(CLOSED);
        assertThat(rules.fails()).isZero();
    }

    @Test
    void whileTheCompletedFigureIsShownAsInV1() {
        DotRules rules = completed(new DotRules(false), 3, 0);
        assertThat(rules.select(2)).isEqualTo(IGNORED);
        assertThat(rules.select(1)).isEqualTo(FIRST_AGAIN);
        assertThat(rules.select(3)).isEqualTo(FAIL);
        rules.newFigure(4);
        // The failure made meanwhile counts for the next figure.
        assertThat(rules.fails()).isEqualTo(1);
        assertThat(rules.select(2)).isEqualTo(LINE);
    }

    @Test
    void theDynamicLevelGoesUpAfterThreeEasyFiguresAndDownOtherwise() {
        DotRules rules = new DotRules(true);
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        assertThat(rules.chooseLevel(random)).isZero();
        for (int i = 0; i < 3; i++) {
            completed(rules, 3, 1);
            rules.newFigure(3);
        }
        assertThat(rules.chooseLevel(random)).isEqualTo(1);
        for (int i = 0; i < 3; i++) {
            completed(rules, 4, 1);
            rules.newFigure(4);
        }
        assertThat(rules.level()).isEqualTo(2);
        completed(rules, 5, 0);
        rules.newFigure(5);
        completed(rules, 5, 2);
        rules.newFigure(5);
        assertThat(rules.level()).isEqualTo(2);
        completed(rules, 5, 0);
        assertThat(rules.level()).isEqualTo(1);
    }

    @Test
    void theLevelStaysBetweenOneAndSeven() {
        DotRules rules = new DotRules(true);
        for (int i = 0; i < 3; i++) {
            completed(rules, 3, 2);
            rules.newFigure(3);
        }
        assertThat(rules.level()).isZero();
        for (int i = 0; i < 30; i++) {
            completed(rules, 3, 0);
            rules.newFigure(3);
        }
        assertThat(rules.level()).isEqualTo(7);
    }

    @Test
    void staticLevelsAreDrawnAtRandom() {
        DotRules rules = new DotRules(false);
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        boolean[] seen = new boolean[Figures.LEVELS];
        for (int i = 0; i < 500; i++) {
            seen[rules.chooseLevel(random)] = true;
        }
        assertThat(seen).containsOnly(true);
    }

    @Test
    void figuresHaveLevelPlusThreeDots() {
        for (int level = 0; level < Figures.LEVELS; level++) {
            for (int index = 0; index < Figures.PER_LEVEL; index++) {
                int expected = level == 7 && index == 4 ? 11 : level + 3;
                assertThat(Figures.dots(level, index)).hasNumberOfRows(expected);
            }
        }
        assertThat(Figures.dots(0, 0)[1]).containsExactly(900, 200);
    }

    /** Completes a figure of {@code dots} dots after {@code fails} failures. */
    private static DotRules completed(DotRules rules, int dots, int fails) {
        rules.newFigure(dots);
        for (int i = 0; i < fails; i++) {
            assertThat(rules.select(dots)).isEqualTo(FAIL);
        }
        for (int number = 2; number <= dots; number++) {
            assertThat(rules.select(number)).isEqualTo(LINE);
        }
        assertThat(rules.select(1)).isEqualTo(CLOSED);
        return rules;
    }
}
