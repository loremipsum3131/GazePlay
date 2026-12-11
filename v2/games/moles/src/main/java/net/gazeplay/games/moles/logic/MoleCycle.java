package net.gazeplay.games.moles.logic;

/**
 * Life of one mole (v1 {@code MolesChar} flags {@code canGoOut}, {@code out}, {@code canTouched},
 * {@code touched}): in its hole, rising, out (the only phase where looking at it counts), sinking.
 */
public final class MoleCycle {

    /** Phases of a mole. */
    public enum Phase {
        /** Hidden in its hole, may be chosen to come out (v1 {@code canGoOut}). */
        IN,
        /** Coming out: the gaze is ignored. */
        RISING,
        /** Out of its hole: a fixation whacks it (v1 {@code out && canTouched && !touched}). */
        OUT,
        /** Going back in: the gaze is ignored. */
        SINKING
    }

    private Phase phase = Phase.IN;
    private boolean whacked;
    private int bonks;

    /** Current phase. */
    public Phase phase() {
        return phase;
    }

    /** Whether the mole is in its hole and may be chosen to come out. */
    public boolean canGoOut() {
        return phase == Phase.IN;
    }

    /** Whether a fixation on the mole counts. */
    public boolean accepting() {
        return phase == Phase.OUT;
    }

    /** Whether the current (or last) way back in follows a whack: shorter animation. */
    public boolean whacked() {
        return whacked;
    }

    /** The mole starts coming out. */
    public void rise() {
        require(Phase.IN);
        phase = Phase.RISING;
    }

    /** The mole is out: the gaze counts until it is whacked or its stay-out delay elapses. */
    public void risen() {
        require(Phase.RISING);
        phase = Phase.OUT;
    }

    /**
     * A fixation completed on the mole.
     *
     * @return {@code true} if it whacked the mole, {@code false} if the mole was not out (ignored, as in v1)
     */
    public boolean whack() {
        if (phase != Phase.OUT) {
            return false;
        }
        phase = Phase.SINKING;
        whacked = true;
        return true;
    }

    /**
     * A stay-out delay elapsed. As in v1, a delay drawn during an earlier stay may still be running (it is not
     * cancelled by a whack) and send the mole back early; it only acts while the mole is out.
     *
     * @return {@code true} if the mole goes back in
     */
    public boolean timeOut() {
        if (phase != Phase.OUT) {
            return false;
        }
        phase = Phase.SINKING;
        whacked = false;
        return true;
    }

    /** The mole is back in its hole. */
    public void sunk() {
        require(Phase.SINKING);
        phase = Phase.IN;
    }

    /**
     * Sound of the next whack of this mole: each mole alternates between the two sounds, starting with the
     * first one (v1 {@code bonk++ % 2}).
     *
     * @return 1 or 2
     */
    public int nextBonk() {
        return bonks++ % 2 == 0 ? 1 : 2;
    }

    private void require(Phase expected) {
        if (phase != expected) {
            throw new IllegalStateException("Mole " + phase + ", expected " + expected);
        }
    }
}
