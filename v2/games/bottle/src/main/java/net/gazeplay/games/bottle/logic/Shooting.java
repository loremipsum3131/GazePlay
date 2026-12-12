package net.gazeplay.games.bottle.logic;

/**
 * Score and throws of v1 {@code BottleGame}: one ball at a time ({@code isBroken}); each ball that lands breaks
 * its bottle and scores; the game is won when every bottle is broken, except with endless bottles, which come
 * back.
 */
public final class Shooting {

    private final int bottles;
    private final boolean endless;
    private boolean throwing;
    private int score;

    public Shooting(int bottles, boolean endless) {
        this.bottles = bottles;
        this.endless = endless;
    }

    /** A bottle was chosen: true if a ball is thrown, false while another ball is in the air (v1 ignores it). */
    public boolean tryThrow() {
        if (throwing) {
            return false;
        }
        throwing = true;
        return true;
    }

    /** A ball landed: its bottle breaks and the score goes up. Returns true if the game is won. */
    public boolean landed() {
        throwing = false;
        score++;
        return !endless && score == bottles;
    }

    /** v1: an endless bottle that comes back allows a new throw, even if a ball is in the air. */
    public void bottleBack() {
        throwing = false;
    }

    public int score() {
        return score;
    }
}
