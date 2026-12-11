package net.gazeplay.games.rockpaperscissors.logic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;

class HandSignTest {

    /** Returns scripted values and records the bounds asked for. */
    static final class ScriptedRandom implements RandomGenerator {
        private final int[] values;
        final List<Integer> bounds = new ArrayList<>();
        private int next;

        ScriptedRandom(int... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int bound) {
            bounds.add(bound);
            return values[next++];
        }

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }
    }

    @ParameterizedTest(name = "{0} against {1}: {2}")
    @CsvSource({
        "ROCK, ROCK, 0", "ROCK, PAPER, -1", "ROCK, SCISSORS, 1", "ROCK, UNKNOWN, 1",
        "PAPER, ROCK, 1", "PAPER, PAPER, 0", "PAPER, SCISSORS, -1", "PAPER, UNKNOWN, 1",
        "SCISSORS, ROCK, -1", "SCISSORS, PAPER, 1", "SCISSORS, SCISSORS, 0", "SCISSORS, UNKNOWN, 1",
        "UNKNOWN, ROCK, -1", "UNKNOWN, PAPER, -1", "UNKNOWN, SCISSORS, -1", "UNKNOWN, UNKNOWN, -1"})
    void fightFollowsTheV1Table(HandSign sign, HandSign opponent, int result) {
        assertThat(sign.fight(opponent)).isEqualTo(result);
    }

    @ParameterizedTest
    @EnumSource(value = HandSign.class, names = "UNKNOWN", mode = EnumSource.Mode.EXCLUDE)
    void everySignBeatsExactlyOneOtherAndLosesToExactlyOne(HandSign sign) {
        long wins = 0;
        long losses = 0;
        for (HandSign other : HandSign.playable()) {
            int result = sign.fight(other);
            assertThat(other.fight(sign)).isEqualTo(-result);
            wins += result == 1 ? 1 : 0;
            losses += result == -1 ? 1 : 0;
        }
        assertThat(wins).isEqualTo(1);
        assertThat(losses).isEqualTo(1);
    }

    @Test
    void drawUsesTheV1OrderAmongThreeSigns() {
        ScriptedRandom random = new ScriptedRandom(0, 1, 2);
        assertThat(HandSign.draw(random)).isEqualTo(HandSign.ROCK);
        assertThat(HandSign.draw(random)).isEqualTo(HandSign.PAPER);
        assertThat(HandSign.draw(random)).isEqualTo(HandSign.SCISSORS);
        assertThat(random.bounds).containsExactly(3, 3, 3);
    }

    @Test
    void buttonsAreAtOneThreeAndFiveSixthsOfTheWidth() {
        assertThat(HandSign.ROCK.buttonCentreX()).isEqualTo(1.0 / 6.0);
        assertThat(HandSign.PAPER.buttonCentreX()).isEqualTo(3.0 / 6.0);
        assertThat(HandSign.SCISSORS.buttonCentreX()).isEqualTo(5.0 / 6.0);
    }

    @Test
    void picturesKeepTheV1Names() {
        assertThat(HandSign.ROCK.picture()).isEqualTo("images/rock.png");
        assertThat(HandSign.UNKNOWN.picture()).isEqualTo("images/unknown.png");
        assertThat(HandSign.playable()).containsExactly(HandSign.ROCK, HandSign.PAPER, HandSign.SCISSORS);
    }
}
