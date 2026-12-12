package net.gazeplay.games.surviveagainstrobots.logic;

/**
 * A bonus (v1 {@code Bonus}): sometimes left by a killed robot, 100 x 100, for 8 "seconds" (blinking for the
 * last 4); touched or shot by the player, its effect lasts 8 "seconds", shown at the top right with a countdown.
 */
public final class Bonus extends Box {

    /** v1 {@code BonusEnum}, same order. */
    public enum Kind {
        /** Shoots twice as often. */
        FIRERATE,
        /** The player cannot be killed. */
        SHIELD,
        /** Robots at half speed. */
        SLOW
    }

    /** v1 {@code spawningDuration}. */
    static final int DURATION = 8;

    private final Kind kind;
    private final long born;
    // v1 Bonus fields and timer fields
    boolean picked;
    boolean stopped;
    int seconds;
    int frames;
    boolean switchSprite;
    boolean countdown;
    boolean reset;
    boolean shown = true;
    boolean hud;
    String hudText = "";

    Bonus(double x, double y, Kind kind, long born) {
        super(x, y, 100, 100);
        this.kind = kind;
        this.born = born;
    }

    public Kind kind() {
        return kind;
    }

    /** Whether its picture is drawn now (it blinks before it goes). */
    public boolean shown() {
        return shown;
    }

    /** Whether its icon and countdown are shown at the top right (the last one picked of its kind). */
    public boolean hud() {
        return hud;
    }

    /** Countdown text (v1: empty until the first second). */
    public String hudText() {
        return hudText;
    }

    /** Whether it has been picked up (its effect runs). */
    public boolean picked() {
        return picked;
    }

    /** Whether its timer has ended (effect removed). */
    public boolean stopped() {
        return stopped;
    }

    boolean runs(long frame) {
        return frame > born;
    }
}
