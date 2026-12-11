package net.gazeplay.games.moles.logic;

import java.util.random.RandomGenerator;

/** Durations of v1 {@code MolesChar}. */
public final class MoleTiming {

    /** Coming out of the hole (not affected by the animation speed, as in v1). */
    public static final int RISE_MILLIS = 1500;
    /** Going back in after the stay-out delay. */
    public static final int SINK_MILLIS = 1500;
    /** Going back in after a whack. */
    public static final int SINK_WHACKED_MILLIS = 500;

    private static final int STAY_OUT_SPREAD = 2500;
    private static final int STAY_OUT_MIN = 2000;

    private MoleTiming() {
    }

    /**
     * Time out of the hole before going back, at animation speed 1: 2 to 4.5 s, one draw when the mole is out
     * (v1 {@code random.nextInt(2500) + 2000}). The animation speed divides it, as in v1.
     */
    public static int stayOutMillis(RandomGenerator random) {
        return random.nextInt(STAY_OUT_SPREAD) + STAY_OUT_MIN;
    }

    /** Duration of the way back in. */
    public static int sinkMillis(boolean whacked) {
        return whacked ? SINK_WHACKED_MILLIS : SINK_MILLIS;
    }
}
