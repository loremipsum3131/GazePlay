package net.gazeplay.games.trainswitches.logic;

/** v1 layout rules, in pixels of the game area. */
public final class Geometry {

    /** v1 {@code XOFFSET}: margin on the left of the grid. */
    public static final double X_OFFSET = 100;
    /** v1 {@code YOFFSET}: margin at the top of the grid. */
    public static final double Y_OFFSET = 100;
    /** v1 {@code isInside}: a train is at a switch or a station when its centre is within 50 px on each axis. */
    public static final double REACH = 50;

    private Geometry() {
    }

    /** Horizontal position of grid column {@code x} in an area {@code areaWidth} wide. */
    public static double x(double x, double areaWidth, int levelWidth) {
        return (areaWidth - X_OFFSET) / levelWidth * x + X_OFFSET;
    }

    /** Vertical position of grid row {@code y} in an area {@code areaHeight} high. */
    public static double y(double y, double areaHeight, int levelHeight) {
        return (areaHeight - Y_OFFSET) / levelHeight * y + Y_OFFSET;
    }

    /** Whether ({@code x}, {@code y}) is close enough to the centre ({@code cx}, {@code cy}) (v1 {@code isInside}). */
    public static boolean reaches(double x, double y, double cx, double cy) {
        return Math.abs(x - cx) <= REACH && Math.abs(y - cy) <= REACH;
    }
}
