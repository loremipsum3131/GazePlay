package net.gazeplay.games.dice.logic;

import java.util.Arrays;
import java.util.random.RandomGenerator;

/**
 * Rules of the dice game (v1 {@code Dice}), without JavaFX: all the dice are thrown together; while they roll,
 * a new throw is refused; when they are at rest, their total is shown.
 */
public final class DiceTable {

    private final int[] faces;
    private boolean rolling;

    /** @param count number of dice, from 1 to 6 (v1 variants) */
    public DiceTable(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("At least one die: " + count);
        }
        faces = new int[count];
        // v1: "init rolls to 1s" (each die shows its face 1 before the first throw).
        Arrays.fill(faces, 1);
    }

    /** Number of dice. */
    public int count() {
        return faces.length;
    }

    /** Whether the dice are rolling. */
    public boolean rolling() {
        return rolling;
    }

    /**
     * Throws all the dice, in order (v1 draws the numbers of die 0, then die 1...), unless they are already
     * rolling (v1 {@code active} flag).
     *
     * @return the throws, one per die, or an empty array if the dice are already rolling
     */
    public DieRoll[] roll(RandomGenerator random) {
        if (rolling) {
            return new DieRoll[0];
        }
        rolling = true;
        DieRoll[] rolls = new DieRoll[faces.length];
        for (int i = 0; i < faces.length; i++) {
            rolls[i] = DieRoll.roll(random);
            faces[i] = rolls[i].face();
        }
        return rolls;
    }

    /** The dice are at rest: a new throw is accepted. Returns the total shown (v1 {@code addUp}). */
    public int settle() {
        rolling = false;
        return total();
    }

    /** Sum of the faces of the dice (of the last throw, or of the faces 1 before any throw). */
    public int total() {
        return Arrays.stream(faces).sum();
    }

    /** Face of die {@code index} after the last throw (1 before any throw). */
    public int face(int index) {
        return faces[index];
    }
}
