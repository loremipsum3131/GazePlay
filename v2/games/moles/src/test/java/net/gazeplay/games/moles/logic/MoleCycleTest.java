package net.gazeplay.games.moles.logic;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class MoleCycleTest {

    @Test
    void onlyAMoleOutCanBeWhacked() {
        MoleCycle mole = new MoleCycle();
        assertThat(mole.canGoOut()).isTrue();
        assertThat(mole.whack()).isFalse();

        mole.rise();
        assertThat(mole.canGoOut()).isFalse();
        assertThat(mole.accepting()).isFalse();
        assertThat(mole.whack()).isFalse();

        mole.risen();
        assertThat(mole.accepting()).isTrue();
        assertThat(mole.whack()).isTrue();
        assertThat(mole.whacked()).isTrue();
        assertThat(mole.phase()).isEqualTo(MoleCycle.Phase.SINKING);
        assertThat(mole.accepting()).isFalse();
        // Once per stay.
        assertThat(mole.whack()).isFalse();
        assertThat(mole.timeOut()).isFalse();

        mole.sunk();
        assertThat(mole.canGoOut()).isTrue();
    }

    @Test
    void aMoleNotWhackedGoesBackAtItsDelay() {
        MoleCycle mole = new MoleCycle();
        mole.rise();
        assertThat(mole.timeOut()).isFalse();
        mole.risen();
        assertThat(mole.timeOut()).isTrue();
        assertThat(mole.whacked()).isFalse();
        assertThat(mole.whack()).isFalse();
        mole.sunk();
        assertThat(mole.phase()).isEqualTo(MoleCycle.Phase.IN);
    }

    @Test
    void theWayBackIsShorterAfterAWhack() {
        assertThat(MoleTiming.sinkMillis(true)).isEqualTo(500);
        assertThat(MoleTiming.sinkMillis(false)).isEqualTo(1500);
        assertThat(MoleTiming.RISE_MILLIS).isEqualTo(1500);
    }

    @Test
    void aMoleStaysOutTwoToFourAndAHalfSeconds() {
        SplittableRandom random = new SplittableRandom(3);
        for (int i = 0; i < 1000; i++) {
            assertThat(MoleTiming.stayOutMillis(random)).isBetween(2000, 4499);
        }
    }

    @Test
    void eachMoleAlternatesItsTwoSounds() {
        MoleCycle mole = new MoleCycle();
        MoleCycle other = new MoleCycle();
        assertThat(mole.nextBonk()).isEqualTo(1);
        assertThat(mole.nextBonk()).isEqualTo(2);
        assertThat(other.nextBonk()).isEqualTo(1);
        assertThat(mole.nextBonk()).isEqualTo(1);
    }

    @Test
    void phasesFollowEachOther() {
        MoleCycle mole = new MoleCycle();
        assertThatIllegalStateException().isThrownBy(mole::risen);
        assertThatIllegalStateException().isThrownBy(mole::sunk);
        mole.rise();
        assertThatIllegalStateException().isThrownBy(mole::rise);
    }
}
