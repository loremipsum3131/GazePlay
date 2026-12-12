package net.gazeplay.games.space.logic;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A laser shot of v1: a rectangle translated vertically at constant speed ({@code TranslateTransition} for the
 * spaceship, {@code Timeline} of 15 s for the enemies), then removed.
 * <p>
 * The spaceship's shots also carry the v1 collision watches: at each frame while the shot is still in the list of
 * shots, v1 created one listener per enemy that fires when the shot starts touching it; these listeners are never
 * removed (until the JVM collects them), so a shot keeps hitting after its first hit, invisible, and a boss counts one
 * hit per listener, that is per frame the shot spent in the list beside it.
 */
public final class Shot {

    /** How the shot is shown. */
    public enum Look {
        VISIBLE,
        /** Hit a boss: fades out in 100 ms, but keeps flying (invisible). */
        FADING,
        /** Removed from the scene (it may still fly, invisible, and hit). */
        REMOVED
    }

    /** v1 fade of a shot that hit a boss. */
    static final long FADE = 100;

    private final boolean fromBoss;
    private final boolean upwards;
    private final double x;
    private final double y;
    private final double width;
    private final double height;
    private final long fired;
    private final long duration;
    private final double distance;
    private Look look = Look.VISIBLE;
    private long fadeStart;
    /** Spaceship shots: still in v1 {@code bulletListRec}. */
    private boolean listed = true;
    private final Map<Enemy, Watch> watches = new LinkedHashMap<>();
    /** Enemy shots: whether it touched the spaceship at the last check. */
    private boolean touching;

    /** The v1 listeners of one spaceship shot on one enemy. */
    static final class Watch {
        int listeners;
        boolean touching;

        Watch(boolean touching) {
            this.touching = touching;
        }
    }

    Shot(boolean upwards, boolean fromBoss, double x, double y, double width, double height, long fired, long duration,
         double distance) {
        this.upwards = upwards;
        this.fromBoss = fromBoss;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.fired = fired;
        this.duration = duration;
        this.distance = distance;
    }

    /** Whether the spaceship fired it. */
    public boolean isFromSpaceship() {
        return upwards;
    }

    /** Whether a boss fired it (bigger). */
    public boolean isFromBoss() {
        return fromBoss;
    }

    /** v1 {@code translateY}. */
    public double translateY(long now) {
        double fraction = Math.min(1, (double) (now - fired) / duration);
        return (upwards ? -distance : distance) * fraction;
    }

    /** Whether its transition has ended (v1 {@code onFinished}: removed). */
    public boolean finished(long now) {
        return now - fired >= duration;
    }

    public Box box(long now) {
        return new Box(x, y + translateY(now), width, height);
    }

    public Look look() {
        return look;
    }

    /** Opacity of the shot (1, or fading after a boss hit). */
    public double opacity(long now) {
        return look == Look.FADING ? Math.max(0, 1 - (double) (now - fadeStart) / FADE) : 1;
    }

    void fade(long now) {
        if (look != Look.REMOVED) {
            look = Look.FADING;
            fadeStart = now;
        }
    }

    void remove() {
        look = Look.REMOVED;
    }

    boolean listed() {
        return listed;
    }

    void unlist() {
        listed = false;
    }

    Map<Enemy, Watch> watches() {
        return watches;
    }

    boolean touching() {
        return touching;
    }

    void touching(boolean value) {
        touching = value;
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
}
