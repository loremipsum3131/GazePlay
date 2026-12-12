package net.gazeplay.games.gazerace.logic;

/** v1 {@code playDeathAnimation}: a flash where a car (or the player) was destroyed, shown for 61 frames. */
public final class Flash {

    private final double x;
    private final double y;
    private final double width;
    private final double height;
    private final boolean player;
    private final long born;
    private int frames;
    private int seconds;
    private boolean over;

    Flash(Body body, boolean player, long born) {
        this.x = body.x();
        this.y = body.y();
        this.width = body.width();
        this.height = body.height();
        this.player = player;
        this.born = born;
    }

    /** v1 timer, from the frame after its creation; returns whether the flash ended now. */
    boolean frame(long frame) {
        if (frame <= born || over) {
            return false;
        }
        if (frames == 60) {
            frames = 0;
            seconds++;
        }
        if (seconds == 1) {
            over = true;
            return true;
        }
        frames++;
        return false;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }

    /** Whether it is the flash of the player's car (the race ends with it). */
    public boolean player() {
        return player;
    }

    public boolean over() {
        return over;
    }
}
