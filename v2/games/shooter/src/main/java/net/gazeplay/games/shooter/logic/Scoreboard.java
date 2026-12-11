package net.gazeplay.games.shooter.logic;

/**
 * The v1 score. v1 writes {@code score++} in the label: each shot shows the score <em>before</em> it, so the
 * label reads 0 after the first shot, 1 after the second... Kept as is.
 */
public final class Scoreboard {

    private int score;

    /** Score shown when the game starts. */
    public int initial() {
        return score;
    }

    /** Counts a shot and returns the value v1 displays for it (the score before the shot). */
    public int shoot() {
        return score++;
    }
}
