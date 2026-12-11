package net.gazeplay.games.spotthedifferences.logic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScoreTest {

    @Test
    void countsUntilTheLastDifference() {
        Score score = new Score(3);
        assertThat(score.text()).isEqualTo("0/3");

        assertThat(score.found()).isFalse();
        assertThat(score.found()).isFalse();
        assertThat(score.text()).isEqualTo("2/3");
        assertThat(score.found()).isTrue();
        assertThat(score.foundCount()).isEqualTo(3);
        assertThat(score.text()).isEqualTo("3/3");
    }

    @Test
    void needsAtLeastOneDifference() {
        assertThatThrownBy(() -> new Score(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
