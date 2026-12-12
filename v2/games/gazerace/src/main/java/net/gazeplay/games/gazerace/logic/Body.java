package net.gazeplay.games.gazerace.logic;

/** A rectangle of the race (v1 {@code Rectangle}): wall, barrier, player, car, cone obstacle or lane marking. */
public class Body {

    /** What a body is. */
    public enum Kind {
        /** A wall of the road (white or transparent). */
        WALL,
        /** v1 "death barrier": a transparent wall outside the area. */
        BARRIER,
        PLAYER,
        CAR,
        /** v1 {@code BackgroundRoad} obstacle: an orange stripe with two cones. */
        CONE,
        /** v1 {@code BackgroundRoad}: a lane marking scrolling with the road (not an obstacle). */
        LANE
    }

    private final Kind kind;
    double x;
    double y;
    private final double width;
    private final double height;
    private final boolean shown;

    Body(Kind kind, double x, double y, double width, double height, boolean shown) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.shown = shown;
    }

    public Kind kind() {
        return kind;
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

    /** Whether it is drawn white (walls), or is transparent. */
    public boolean shown() {
        return shown;
    }

    /** v1 {@code isCollidingWithASpecificObstacle}. */
    boolean overlaps(double otherX, double otherY, double otherWidth, double otherHeight) {
        return otherX < x + width && otherX + otherWidth > x && otherY < y + height && otherY + otherHeight > y;
    }
}
