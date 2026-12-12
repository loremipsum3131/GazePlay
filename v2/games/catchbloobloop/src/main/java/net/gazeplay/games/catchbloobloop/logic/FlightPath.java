package net.gazeplay.games.catchbloobloop.logic;

import java.util.List;

/**
 * The crazy flight of BlooBloop from where he was caught to his new place: a zigzag across the whole screen (to the
 * far side, back to the other side at the other height, then to his place), a smooth Catmull-Rom curve through those
 * points, travelled at a constant speed along the curve (the timing curve is applied by the animation). He leans
 * strongly in the direction of the flight and is squashed and stretched in the turns. Positions are centres of his
 * box, in the coordinates of the game area, always within {@code margin} of the edges.
 */
public final class FlightPath {

    /** Largest lean, in degrees (towards the direction of the flight). */
    public static final double MAX_TILT = 35;
    /** Notes of the glide during the flight (rising then falling: C6 E6 G6 C7 E7 C7 G6 E6), Xylophone. */
    public static final List<Integer> GLIDE_KEYS = List.of(84, 88, 91, 96, 100, 96, 91, 88);
    /** General MIDI 14, Xylophone (0-based 13). */
    public static final int GLIDE_PROGRAM = 13;

    private static final int SAMPLES = 240;

    private final Spots.Spot[] points;
    private final double width;
    private final double height;
    private final double margin;
    /** Curve parameter (0..1) at each equal step of length along the curve. */
    private final double[] byLength = new double[SAMPLES + 1];
    private final double maxSpeedX;
    private final double maxTurn;

    /**
     * The path from {@code start} to {@code end} in a {@code width} x {@code height} area; {@code upFirst}: the first
     * crossing goes along the top of the screen, the second along the bottom (the other way round otherwise).
     */
    public FlightPath(Spots.Spot start, Spots.Spot end, double width, double height, double margin, boolean upFirst) {
        this.width = width;
        this.height = height;
        this.margin = margin;
        // Waypoints a little inside the margins: the curve swings slightly past them in the turns.
        double insideX = margin + 0.07 * Math.max(0, width - 2 * margin);
        double farX = start.x() < width / 2 ? width - insideX : insideX;
        double nearX = width - farX;
        double topY = margin + 0.15 * Math.max(0, height - 2 * margin);
        double bottomY = height - margin - 0.15 * Math.max(0, height - 2 * margin);
        Spots.Spot first = new Spots.Spot(farX, upFirst ? topY : bottomY);
        Spots.Spot second = new Spots.Spot(nearX, upFirst ? bottomY : topY);
        points = new Spots.Spot[] {start, start, first, second, end, end};

        double[] length = new double[SAMPLES + 1];
        Spots.Spot last = raw(0);
        for (int i = 1; i <= SAMPLES; i++) {
            Spots.Spot at = raw((double) i / SAMPLES);
            length[i] = length[i - 1] + at.distanceTo(last);
            last = at;
        }
        int j = 0;
        for (int i = 0; i <= SAMPLES; i++) {
            double wanted = length[SAMPLES] * i / SAMPLES;
            while (j < SAMPLES && length[j + 1] < wanted) {
                j++;
            }
            double span = j < SAMPLES ? length[j + 1] - length[j] : 1;
            double fraction = span > 0 ? (wanted - length[j]) / span : 0;
            byLength[i] = Math.min(1, (j + Math.clamp(fraction, 0, 1)) / SAMPLES);
        }
        double speed = 1e-9;
        double turn = 1e-9;
        for (int i = 1; i < SAMPLES; i++) {
            double t = (double) i / SAMPLES;
            speed = Math.max(speed, Math.abs(velocityX(t)));
            turn = Math.max(turn, rawTurn(t));
        }
        maxSpeedX = speed;
        maxTurn = turn;
    }

    /** Centre of the box at {@code t} (0 = start, 1 = end), at a constant speed along the curve. */
    public Spots.Spot at(double t) {
        Spots.Spot raw = raw(param(t));
        return new Spots.Spot(clamp(raw.x(), width), clamp(raw.y(), height));
    }

    /**
     * Lean at {@code t}, in degrees: towards the horizontal direction of the flight, up to {@link #MAX_TILT}, and
     * back to 0 at both ends (he takes off and lands upright).
     */
    public double tilt(double t) {
        double lean = Math.clamp(velocityX(t) / maxSpeedX, -1, 1) * MAX_TILT;
        return lean * Math.sin(Math.PI * Math.clamp(t, 0, 1));
    }

    /** How sharp the turn is at {@code t}, from 0 (straight) to 1 (the sharpest turn of the path): the squash. */
    public double turn(double t) {
        return Math.clamp(rawTurn(t) / maxTurn, 0, 1);
    }

    /** The note of the glide to play at {@code t}: index into {@link #GLIDE_KEYS}. */
    public static int glideStep(double t) {
        return Math.clamp((int) Math.floor(t * GLIDE_KEYS.size()), 0, GLIDE_KEYS.size() - 1);
    }

    private double param(double t) {
        double position = Math.clamp(t, 0, 1) * SAMPLES;
        int i = Math.min(SAMPLES - 1, (int) position);
        double fraction = position - i;
        return byLength[i] + (byLength[i + 1] - byLength[i]) * fraction;
    }

    private double velocityX(double t) {
        double h = 1e-3;
        double p = param(t);
        return raw(Math.min(1, p + h)).x() - raw(Math.max(0, p - h)).x();
    }

    /** Change of direction around {@code t} (radians over a small step of the curve). */
    private double rawTurn(double t) {
        double p = param(t);
        double h = 0.04;
        Spots.Spot before = raw(Math.max(0, p - h));
        Spots.Spot here = raw(p);
        Spots.Spot after = raw(Math.min(1, p + h));
        double a = Math.atan2(here.y() - before.y(), here.x() - before.x());
        double b = Math.atan2(after.y() - here.y(), after.x() - here.x());
        double turn = Math.abs(b - a);
        return turn > Math.PI ? 2 * Math.PI - turn : turn;
    }

    /** The Catmull-Rom curve through the points, by its own parameter (one equal part per segment). */
    private Spots.Spot raw(double u) {
        int segments = points.length - 3;
        double position = Math.clamp(u, 0, 1) * segments;
        int i = Math.min(segments - 1, (int) position);
        double t = position - i;
        Spots.Spot p0 = points[i];
        Spots.Spot p1 = points[i + 1];
        Spots.Spot p2 = points[i + 2];
        Spots.Spot p3 = points[i + 3];
        double t2 = t * t;
        double t3 = t2 * t;
        double x = 0.5 * (2 * p1.x() + (-p0.x() + p2.x()) * t + (2 * p0.x() - 5 * p1.x() + 4 * p2.x() - p3.x()) * t2
            + (-p0.x() + 3 * p1.x() - 3 * p2.x() + p3.x()) * t3);
        double y = 0.5 * (2 * p1.y() + (-p0.y() + p2.y()) * t + (2 * p0.y() - 5 * p1.y() + 4 * p2.y() - p3.y()) * t2
            + (-p0.y() + 3 * p1.y() - 3 * p2.y() + p3.y()) * t3);
        return new Spots.Spot(x, y);
    }

    private double clamp(double value, double size) {
        return size > 2 * margin ? Math.clamp(value, margin, size - margin) : size / 2;
    }
}
