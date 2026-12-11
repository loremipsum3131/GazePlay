package net.gazeplay.games.egg.logic;

import net.gazeplay.games.egg.logic.Hatching.Step;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HatchingTest {

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    void crackStepsThenHatchThenNothing(int steps) {
        Hatching hatching = new Hatching(steps, false);
        for (int i = 1; i < steps; i++) {
            assertThat(hatching.accepting()).isTrue();
            assertThat(hatching.fixationCompleted()).isEqualTo(Step.CRACK);
            assertThat(hatching.turn()).isEqualTo(i);
        }
        assertThat(hatching.accepting()).isTrue();
        assertThat(hatching.fixationCompleted()).isEqualTo(Step.HATCH);
        assertThat(hatching.hatched()).isTrue();
        assertThat(hatching.fixationCompleted()).isEqualTo(Step.NONE);
        assertThat(hatching.turn()).isEqualTo(steps);
    }

    @Test
    void topShellFadesAsInV1() {
        Hatching hatching = new Hatching(4, false);
        assertThat(hatching.topShellOpacity()).isEqualTo(1.0);
        hatching.fixationCompleted();
        // v1: 1 - turn / (float) (steps - 1), float arithmetic.
        assertThat(hatching.topShellOpacity()).isEqualTo((double) (1 - 1 / 3f));
        hatching.fixationCompleted();
        assertThat(hatching.topShellOpacity()).isEqualTo((double) (1 - 2 / 3f));
        hatching.fixationCompleted();
        assertThat(hatching.topShellOpacity()).isZero();
        hatching.fixationCompleted();
        assertThat(hatching.topShellOpacity()).isZero();
    }

    @Test
    void twoStepsHideTheTopShellAtOnce() {
        Hatching hatching = new Hatching(2, false);
        hatching.fixationCompleted();
        assertThat(hatching.topShellOpacity()).isZero();
    }

    @Test
    void shellsShrinkOnlyAtIntermediateStepsInShrinkMode() {
        Hatching shrinking = new Hatching(3, true);
        Hatching classic = new Hatching(3, false);
        shrinking.fixationCompleted();
        classic.fixationCompleted();
        assertThat(shrinking.shellScale()).isEqualTo(0.9);
        shrinking.fixationCompleted();
        assertThat(shrinking.shellScale()).isEqualTo(0.9 * 0.9);
        shrinking.fixationCompleted();
        assertThat(shrinking.shellScale()).isEqualTo(0.9 * 0.9);
        assertThat(classic.shellScale()).isEqualTo(1.0);
    }

    @Test
    void rejectsFewerThanTwoSteps() {
        assertThatThrownBy(() -> new Hatching(1, false)).isInstanceOf(IllegalArgumentException.class);
    }
}
