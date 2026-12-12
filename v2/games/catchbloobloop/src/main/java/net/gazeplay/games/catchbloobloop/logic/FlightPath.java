package net.gazeplay.games.catchbloobloop.logic;

import java.util.List;

/**
 * The joyful flight of BlooBloop from where he was caught to his new place: a wave (cubic Bézier curve) that rises
 * on one side of the straight line and dips on the other, its control points kept inside the area, with a tilt in
 * the direction of the flight. Positions are centres of his box, in the coordinates of the game area.
 */
public final class FlightPath {

    /** Height of the wave, as a fraction of the distance flown. */
    static final double WAVE = 0.45;
    /** Largest tilt, in degrees (towards the direction of the flight). */
    public static final double MAX_TILT = 18;
    /** Notes of the glide during the flight (rising then falling: C6 E6 G6 C7 E7 C7 G6 E6), Xylophone. */
    public static final List<Integer> GLIDE_KEYS = List.of(84, 88, 91, 96, 100, 96, 91, 88);
    /** General MIDI 14, Xylophone (0-based 13). */
    public static final int GLIDE_PROGRAM = 13;

    private final Spots.Spot start;
    private final Spots.Spot first;
    private final Spots.Spot second;
    private final Spots.Spot end;

    /**
     * The path from {@code start} to {@code end}; the control points are kept within {@code margin} of the edges
     * of a {@code width} x {@code height} area (the whole curve then stays inside: it lies in the hull of its control
     * points).
     */
    public FlightPath(Spots.Spot start, Spots.Spot end, double width, double height, double margin, boolean upFirst) {
        this.start = start;
        this.end = end;
        double dx = end.x() - start.x();
        double dy = end.y() - start.y();
        double length = Math.hypot(dx, dy);
        // Unit normal of the straight line; the wave goes up on the screen first when asked.
        double nx = length == 0 ? 0 : -dy / length;
        double ny = length == 0 ? -1 : dx / length;
        if ((ny > 0) == upFirst) {
            nx = -nx;
            ny = -ny;
        }
        double wave = Math.max(length * WAVE, 80);
        first = clamp(new Spots.Spot(start.x() + dx * 0.25 + nx * wave, start.y() + dy * 0.25 + ny * wave),
            width, height, margin);
        second = clamp(new Spots.Spot(start.x() + dx * 0.75 - nx * wave * 0.6, start.y() + dy * 0.75 - ny * wave * 0.6),
            width, height, margin);
    }

    /** Centre of the box at {@code t} (0 = start, 1 = end). */
    public Spots.Spot at(double t) {
        double u = 1 - t;
        double a = u * u * u;
        double b = 3 * u * u * t;
        double c = 3 * u * t * t;
        double d = t * t * t;
        return new Spots.Spot(a * start.x() + b * first.x() + c * second.x() + d * end.x(),
            a * start.y() + b * first.y() + c * second.y() + d * end.y());
    }

    /**
     * Tilt at {@code t}, in degrees: leaning towards the horizontal direction of the flight, up to
     * {@link #MAX_TILT}, and back to 0 at both ends (he takes off and lands upright).
     */
    public double tilt(double t) {
        double u = 1 - t;
        double velocityX = 3 * u * u * (first.x() - start.x()) + 6 * u * t * (second.x() - first.x())
            + 3 * t * t * (end.x() - second.x());
        double speed = Math.max(1, Math.abs(end.x() - start.x()) + Math.abs(end.y() - start.y()));
        double lean = Math.clamp(velocityX / speed, -1, 1) * MAX_TILT;
        return lean * Math.sin(Math.PI * t);
    }

    /** The note of the glide to play at {@code t}: index into {@link #GLIDE_KEYS}. */
    public static int glideStep(double t) {
        return Math.clamp((int) Math.floor(t * GLIDE_KEYS.size()), 0, GLIDE_KEYS.size() - 1);
    }

    private static Spots.Spot clamp(Spots.Spot point, double width, double height, double margin) {
        double x = width > 2 * margin ? Math.clamp(point.x(), margin, width - margin) : width / 2;
        double y = height > 2 * margin ? Math.clamp(point.y(), margin, height - margin) : height / 2;
        return new Spots.Spot(x, y);
    }
}
