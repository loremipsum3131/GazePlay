package net.gazeplay.games.moles.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Chooses the moles that come out (v1 {@code Moles.play} and {@code chooseMoleToOut}): every 500 ms, a number
 * {@code n} in [0, 6) is drawn; a mole comes out if at most 3 moles are out of their hole, or at most
 * {@code 4 + n}. The mole is then drawn among those in their hole. Same draws, in the same order, as v1.
 */
public final class Spawner {

    /** Period of the draws (v1 {@code Timer.schedule(task, 0, 500)}), not affected by the animation speed. */
    public static final int TICK_MILLIS = 500;
    /** Bound of the draw {@code n}. */
    public static final int DRAW_BOUND = 6;

    private Spawner() {
    }

    /**
     * v1 rule, kept as written: at most 3 moles out, or {@code n == k} with at most {@code 4 + k} moles out.
     *
     * @param molesOut moles not in their hole (rising, out or sinking: v1 {@code nbMolesOut})
     * @param draw     the number drawn in [0, 6)
     */
    public static boolean shouldSpawn(int molesOut, int draw) {
        if (molesOut <= 3) {
            return true;
        }
        for (int k = 0; k < DRAW_BOUND; k++) {
            if (molesOut <= 4 + k && draw == k) {
                return true;
            }
        }
        return false;
    }

    /**
     * One tick: draws {@code n}, then, if a mole must come out, draws it among the moles in their hole.
     *
     * @return index of the mole to bring out, or -1
     */
    public static int tick(List<MoleCycle> moles, RandomGenerator random) {
        int draw = random.nextInt(DRAW_BOUND);
        int out = 0;
        List<Integer> available = new ArrayList<>();
        for (int i = 0; i < moles.size(); i++) {
            if (moles.get(i).canGoOut()) {
                available.add(i);
            } else {
                out++;
            }
        }
        // The rule refuses an 11th mole: with 10 holes, "available" is never empty here (v1 relied on it).
        if (!shouldSpawn(out, draw) || available.isEmpty()) {
            return -1;
        }
        return available.get(random.nextInt(available.size()));
    }
}
