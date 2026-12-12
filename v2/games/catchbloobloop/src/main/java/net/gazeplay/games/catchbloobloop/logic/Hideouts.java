package net.gazeplay.games.catchbloobloop.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Hiding places: now and then BlooBloop pops up at an edge or in a corner of the screen, part of his box beyond the
 * edge, leaning inwards, as if he came out from behind it; or behind a foreground element of the backdrop, part of
 * his box behind it. At least {@value #MIN_VISIBLE} of his box is seen; his gaze target is that visible part (on
 * screen, never under an element). Never in the top right corner (the application's Menu button, and the sun or the
 * moon of the backdrops) nor at the top edge (he would hang upside down).
 */
public final class Hideouts {

    /** Smallest visible part of the box. */
    public static final double MIN_VISIBLE = 0.7;
    /**
     * Smallest side of the visible part, in pixels: a smaller gaze target would be hard to fixate (small mascot
     * on a small screen). No hiding place then (edges first, then corners, are left out).
     */
    public static final double MIN_TARGET = 100;
    /** Part of the box beyond an edge (one edge: 73 % visible). */
    static final double EDGE_OUT = 0.27;
    /** Part of the box beyond each edge of a corner (72 % visible). */
    static final double CORNER_OUT = 0.15;
    /** Lean towards the inside of the screen, in degrees. */
    public static final double TILT = 25;
    /** Share of the appearances behind a foreground element (when the backdrop has elements). */
    public static final double BEHIND_SHARE = 0.40;
    /** Share of the appearances at an edge or in a corner. */
    public static final double EDGE_SHARE = 0.15;

    private Hideouts() {
    }

    /** Where he hides. */
    public enum Kind {
        LEFT(-1, 0), RIGHT(1, 0), BOTTOM(0, 1), TOP_LEFT(-1, -1), BOTTOM_LEFT(-1, 1), BOTTOM_RIGHT(1, 1),
        /** Behind a foreground element, his head and arms above it. */
        BEHIND_TOP(0, 1),
        /** Behind a foreground element, leaning out on its left side. */
        BEHIND_LEFT(1, 0),
        /** Behind a foreground element, leaning out on its right side. */
        BEHIND_RIGHT(-1, 0);

        /** Direction he comes out from (an edge, or the element): -1 left/top, 1 right/bottom, 0 none. */
        public final int outX;
        public final int outY;

        Kind(int outX, int outY) {
            this.outX = outX;
            this.outY = outY;
        }

        /** Whether he hides behind a foreground element (rather than beyond an edge of the screen). */
        public boolean behind() {
            return name().startsWith("BEHIND");
        }
    }

    /** A rectangle of the game area. */
    public record Box(double x, double y, double width, double height) {

        public double area() {
            return width * height;
        }

        /** Whether the two boxes overlap (boxes that only touch, to rounding errors, do not). */
        public boolean intersects(Box other) {
            return x < other.x + other.width - EPSILON && other.x < x + width - EPSILON
                && y < other.y + other.height - EPSILON && other.y < y + height - EPSILON;
        }

        /** Whether {@code other} lies inside this box (to rounding errors). */
        public boolean contains(Box other) {
            return other.x >= x - EPSILON && other.y >= y - EPSILON && other.x + other.width <= x + width + EPSILON
                && other.y + other.height <= y + height + EPSILON;
        }

        /** The part of this box inside {@code other} (empty when they do not overlap). */
        public Box clip(Box other) {
            double left = Math.max(x, other.x);
            double top = Math.max(y, other.y);
            double right = Math.min(x + width, other.x + other.width);
            double bottom = Math.min(y + height, other.y + other.height);
            return new Box(left, top, Math.max(0, right - left), Math.max(0, bottom - top));
        }
    }

    /**
     * A hiding place.
     *
     * @param kind    edge, corner, or behind a foreground element
     * @param centre  centre of his whole box (partly off screen or behind the element)
     * @param visible the part of his box that is seen (on screen, not behind the element's opaque box): his gaze
     *                target
     * @param tilt    lean in degrees (positive: clockwise)
     */
    public record Hideout(Kind kind, Spots.Spot centre, Box visible, double tilt, int element) {

        /** An edge or corner hiding place (no element). */
        public Hideout(Kind kind, Spots.Spot centre, Box visible, double tilt) {
            this(kind, centre, visible, tilt, -1);
        }
    }

    /** What the next appearance is: a normal place, behind an element, or at an edge or in a corner. */
    public enum Plan {
        NORMAL, BEHIND, EDGE
    }

    /** Which hiding places {@link #next} may choose. */
    public enum Family {
        ANY, BEHIND, EDGE
    }

    /** Rounding tolerance of the box comparisons, in pixels. */
    static final double EPSILON = 1e-6;

    /** Part of his box behind a foreground element, above it (his feet and the bottom of his body). */
    static final double BEHIND_OUT = 0.28;
    /** Part of his box behind a foreground element, at its side (never his eyes). */
    static final double BESIDE_OUT = 0.22;
    /** At the side of an element, it must be at least this tall (in sides of his box) to hide him convincingly. */
    static final double BESIDE_MIN_HEIGHT = 0.6;
    /** Above an element, at least this part of his box width overlaps it. */
    static final double ABOVE_MIN_OVERLAP = 0.4;

    /**
     * What the next appearance is: about {@value #BEHIND_SHARE} behind an element (when there are elements),
     * {@value #EDGE_SHARE} at an edge or in a corner, the rest at a normal place.
     */
    public static Plan plan(RandomGenerator random, boolean elements) {
        double draw = random.nextDouble();
        if (elements && draw < BEHIND_SHARE) {
            return Plan.BEHIND;
        }
        return draw < (elements ? BEHIND_SHARE : 0) + EDGE_SHARE ? Plan.EDGE : Plan.NORMAL;
    }

    /** {@link #next(RandomGenerator, double, double, double, Box, List, Spots.Spot)} without foreground elements. */
    public static Hideout next(RandomGenerator random, double width, double height, double side, Box reserved,
                               Spots.Spot previous) {
        return next(random, width, height, side, reserved, List.of(), previous);
    }

    /**
     * A hiding place for a box of {@code side} pixels in a {@code width} x {@code height} area, at an edge, in a
     * corner or behind one of the foreground elements {@code covers} (their opaque boxes), its visible part clear of
     * {@code reserved} (the Menu button) and of every element, as far as possible from {@code previous} (at least
     * {@link Spots#minDistance} when one is), or null when no hiding place leaves a gaze target of at least
     * {@link #MIN_TARGET} pixels a side.
     */
    public static Hideout next(RandomGenerator random, double width, double height, double side, Box reserved,
                               List<Box> covers, Spots.Spot previous) {
        return next(random, width, height, side, reserved, covers, previous, Family.ANY, -1);
    }

    /**
     * The same, from the hiding places of {@code family} only, never behind the element of index {@code excluded}
     * (the previous one: never twice behind the same element in a row).
     */
    public static Hideout next(RandomGenerator random, double width, double height, double side, Box reserved,
                               List<Box> covers, Spots.Spot previous, Family family, int excluded) {
        Box area = new Box(0, 0, width, height);
        List<Integer> allowed = new ArrayList<>();
        for (int i = 0; i < covers.size(); i++) {
            if (i != excluded) {
                allowed.add(i);
            }
        }
        List<Kind> edges = new ArrayList<>();
        List<Kind> elements = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            if (kind.behind() && !allowed.isEmpty() && family != Family.EDGE) {
                elements.add(kind);
            } else if (!kind.behind() && family != Family.BEHIND) {
                edges.add(kind);
            }
        }
        List<Kind> kinds = new ArrayList<>(edges);
        kinds.addAll(elements);
        List<Hideout> candidates = new ArrayList<>();
        for (int i = 0; i < 32 && !kinds.isEmpty(); i++) {
            // Behind an element as often as at an edge or in a corner, when there are elements.
            List<Kind> pool = elements.isEmpty() || (!edges.isEmpty() && random.nextBoolean()) ? edges : elements;
            Kind kind = pool.get(random.nextInt(pool.size()));
            int element = kind.behind() ? allowed.get(random.nextInt(allowed.size())) : -1;
            Hideout hideout = kind.behind()
                ? behind(random, kind, element, covers.get(element), width, height, side)
                : place(random, kind, width, height, side, area);
            if (hideout != null && !hideout.visible().intersects(reserved)
                && covers.stream().noneMatch(cover -> cover.intersects(hideout.visible()))) {
                candidates.add(hideout);
            }
        }
        if (candidates.isEmpty() || kinds.isEmpty()) {
            return null;
        }
        if (previous == null) {
            return candidates.getFirst();
        }
        double wanted = Spots.minDistance(width, height);
        Hideout farthest = candidates.getFirst();
        for (Hideout candidate : candidates) {
            if (candidate.centre().distanceTo(previous) >= wanted) {
                return candidate;
            }
            if (candidate.centre().distanceTo(previous) > farthest.centre().distanceTo(previous)) {
                farthest = candidate;
            }
        }
        return farthest;
    }

    private static Hideout place(RandomGenerator random, Kind kind, double width, double height, double side,
                                 Box area) {
        double out = kind.outX != 0 && kind.outY != 0 ? CORNER_OUT : EDGE_OUT;
        double x = switch (kind.outX) {
            case -1 -> side / 2 - out * side;
            case 1 -> width - side / 2 + out * side;
            default -> between(random, side / 2, width - side / 2);
        };
        double y = switch (kind.outY) {
            case -1 -> side / 2 - out * side;
            case 1 -> height - side / 2 + out * side;
            // Along a side edge: keep his face in the lower two thirds, where the eyes go first.
            default -> between(random, Math.max(side / 2, Math.min(height / 3, height - side / 2)), height - side / 2);
        };
        Spots.Spot centre = new Spots.Spot(x, y);
        Box box = new Box(x - side / 2, y - side / 2, side, side);
        Box visible = box.clip(area);
        if (visible.area() < MIN_VISIBLE * box.area() - 1e-6
            || Math.min(visible.width(), visible.height()) < MIN_TARGET) {
            return null;
        }
        double tilt = kind.outX != 0 ? -kind.outX * TILT : (random.nextBoolean() ? 1 : -1) * TILT * 0.6;
        return new Hideout(kind, centre, visible, tilt);
    }

    /**
     * Behind {@code cover}: above it (the lower part of his box behind it) or beside it (one side behind it), his
     * whole box on screen; the visible part is his box less the rows or columns of the element's opaque box.
     */
    private static Hideout behind(RandomGenerator random, Kind kind, int element, Box cover, double width,
                                  double height, double side) {
        double x;
        double y;
        Box visible;
        switch (kind) {
            case BEHIND_TOP -> {
                // His box over the element, overlapping at least 40 % of his width (or the whole element).
                double overlap = Math.min(ABOVE_MIN_OVERLAP * side, cover.width());
                double low = Math.max(0, cover.x() + overlap - side);
                double high = Math.min(width - side, cover.x() + cover.width() - overlap);
                if (high < low) {
                    return null;
                }
                x = between(random, low, high);
                y = cover.y() + BEHIND_OUT * side - side;
                visible = new Box(x, y, side, cover.y() - y);
            }
            case BEHIND_LEFT, BEHIND_RIGHT -> {
                if (cover.height() < BESIDE_MIN_HEIGHT * side) {
                    return null;
                }
                double hidden = BESIDE_OUT * side;
                boolean left = kind == Kind.BEHIND_LEFT;
                x = left ? cover.x() + hidden - side : cover.x() + cover.width() - hidden;
                y = Math.min(height, cover.y() + cover.height()) - side - 0.02 * side;
                visible = left ? new Box(x, y, cover.x() - x, side) : new Box(cover.x() + cover.width(), y,
                    x + side - cover.x() - cover.width(), side);
            }
            default -> throw new IllegalArgumentException("Not behind an element: " + kind);
        }
        Box box = new Box(x, y, side, side);
        if (!new Box(0, 0, width, height).contains(box) || visible.area() < MIN_VISIBLE * box.area() - 1e-6
            || Math.min(visible.width(), visible.height()) < MIN_TARGET) {
            return null;
        }
        // Leaning out of the element: away from its centre.
        double away = x + side / 2 < cover.x() + cover.width() / 2 ? -1 : 1;
        double tilt = kind == Kind.BEHIND_TOP ? away * TILT * 0.6 : -kind.outX * TILT;
        return new Hideout(kind, new Spots.Spot(x + side / 2, y + side / 2), visible, tilt, element);
    }

    private static double between(RandomGenerator random, double min, double max) {
        return max > min ? min + random.nextDouble() * (max - min) : (min + max) / 2;
    }
}
