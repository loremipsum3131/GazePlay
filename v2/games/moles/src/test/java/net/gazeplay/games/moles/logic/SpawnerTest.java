package net.gazeplay.games.moles.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;

class SpawnerTest {

    /** v1 {@code Moles.play} TimerTask, copied as written. */
    private static boolean v1(int out, int n) {
        if (out <= 3) {
            return true;
        } else if ((out <= 4) && (n == 0)) {
            return true;
        } else if ((out <= 5) && (n == 1)) {
            return true;
        } else if ((out <= 6) && (n == 2)) {
            return true;
        } else if ((out <= 7) && (n == 3)) {
            return true;
        } else if ((out <= 8) && (n == 4)) {
            return true;
        } else {
            return (out <= 9) && (n == 5);
        }
    }

    @Test
    void theRuleIsTheV1Chain() {
        for (int out = 0; out <= FieldLayout.HOLES; out++) {
            for (int n = 0; n < Spawner.DRAW_BOUND; n++) {
                assertThat(Spawner.shouldSpawn(out, n)).as("out %d, n %d", out, n).isEqualTo(v1(out, n));
            }
        }
    }

    @Test
    void theFewerMolesOutTheLikelierANewOne() {
        assertThat(Spawner.shouldSpawn(4, 5)).isTrue();
        assertThat(Spawner.shouldSpawn(5, 0)).isFalse();
        assertThat(Spawner.shouldSpawn(9, 4)).isFalse();
        assertThat(Spawner.shouldSpawn(9, 5)).isTrue();
        assertThat(Spawner.shouldSpawn(10, 5)).isFalse();
    }

    @Test
    void aTickDrawsNThenAHoleAmongTheMolesInTheirHole() {
        List<MoleCycle> moles = moles();
        moles.get(0).rise();
        moles.get(3).rise();
        ScriptedRandom random = new ScriptedRandom(2, 1);

        int hole = Spawner.tick(moles, random);

        // Available holes: 1, 2, 4, 5, ... 9; the 2nd one is hole 2.
        assertThat(hole).isEqualTo(2);
        assertThat(random.bounds).containsExactly(6, 8);
    }

    @Test
    void aRefusedTickDrawsOnlyN() {
        List<MoleCycle> moles = moles();
        for (int i = 0; i < 6; i++) {
            moles.get(i).rise();
        }
        ScriptedRandom random = new ScriptedRandom(0);

        assertThat(Spawner.tick(moles, random)).isEqualTo(-1);
        assertThat(random.bounds).containsExactly(6);
    }

    @Test
    void allTenMolesMayBeOutThenNoneMore() {
        List<MoleCycle> moles = moles();
        RandomGenerator random = new java.util.SplittableRandom(7);
        for (int i = 0; i < 1000; i++) {
            int hole = Spawner.tick(moles, random);
            if (hole >= 0) {
                moles.get(hole).rise();
            }
        }
        assertThat(moles.stream().filter(MoleCycle::canGoOut)).isEmpty();
        assertThat(Spawner.tick(moles, random)).isEqualTo(-1);
    }

    private static List<MoleCycle> moles() {
        List<MoleCycle> moles = new ArrayList<>();
        for (int i = 0; i < FieldLayout.HOLES; i++) {
            moles.add(new MoleCycle());
        }
        return moles;
    }

    /** Returns the scripted values and records the bounds asked. */
    private static final class ScriptedRandom implements RandomGenerator {
        private final Deque<Integer> values = new ArrayDeque<>();
        private final List<Integer> bounds = new ArrayList<>();

        ScriptedRandom(Integer... values) {
            this.values.addAll(List.of(values));
        }

        @Override
        public int nextInt(int bound) {
            bounds.add(bound);
            return values.removeFirst();
        }

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }
    }
}
