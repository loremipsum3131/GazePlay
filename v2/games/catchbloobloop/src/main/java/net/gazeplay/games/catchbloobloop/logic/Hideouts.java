package net.gazeplay.games.catchbloobloop.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Hiding places: now and then BlooBloop pops up at an edge or in a corner of the screen, part of his box beyond the
 * edge, leaning inwards, as if he came out from behind it. At least {@value #MIN_VISIBLE} of his box stays on screen;
 * his gaze area is that visible part. Never in the top right corner (the application's Menu button, and the sun or
 * the moon of the backdrops) nor at the top edge (he would hang upside down).
 */
public final class Hideouts {

    /** Smallest visible part of the box. */
    public static final double MIN_VISIBLE = 0.7;
    /** Part of the box beyond an edge (one edge: 73 % visible). */
    static final double EDGE_OUT = 0.27;
    /** Part of the box beyond each edge of a corner (72 % visible). */
    static final double CORNER_OUT = 0.15;
    /** Lean towards the inside of the screen, in degrees. */
    public static final double TILT = 25;
    /** About one appearance in three is a hiding place. */
    static final int ONE_IN = 3;

    private Hideouts() {
    }

    /** Where he hides. */
    public enum Kind {
        LEFT(-1, 0), RIGHT(1, 0), BOTTOM(0, 1), TOP_LEFT(-1, -1), BOTTOM_LEFT(-1, 1), BOTTOM_RIGHT(1, 1);

        /** Direction of the edge he comes out from: -1 left/top, 1 right/bottom, 0 none. */
        public final int outX;
        public final int outY;

        Kind(int outX, int outY) {
            this.outX = outX;
            this.outY = outY;
        }
    }

    /** A rectangle of the game area. */
    public record Box(double x, double y, double width, double height) {

        public double area() {
            return width * height;
        }

        public boolean intersects(Box other) {
            return x < other.x + other.width && other.x < x + width && y < other.y + other.height
                && other.y < y + height;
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
     * @param kind    edge or corner
     * @param centre  centre of his whole box (partly off screen)
     * @param visible the part of his box on screen: his gaze area
     * @param tilt    lean in degrees (positive: clockwise)
     */
    public record Hideout(Kind kind, Spots.Spot centre, Box visible, double tilt) {
    }

    /** Whether the next appearance is a hiding place: about one in three, never twice in a row. */
    public static boolean chooses(RandomGenerator random, boolean previousWasHideout) {
        return !previousWasHideout && random.nextInt(ONE_IN) == 0;
    }

    /**
     * A hiding place for a box of {@code side} pixels in a {@code width} x {@code height} area, its visible part
     * clear of {@code reserved} (the Menu button), as far as possible from {@code previous} (at least
     * {@link Spots#minDistance} when one is).
     */
    public static Hideout next(RandomGenerator random, double width, double height, double side, Box reserved,
                               Spots.Spot previous) {
        Box area = new Box(0, 0, width, height);
        List<Hideout> candidates = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            Kind kind = Kind.values()[random.nextInt(Kind.values().length)];
            Hideout hideout = place(random, kind, width, height, side, area);
            if (hideout != null && !hideout.visible().intersects(reserved)) {
                candidates.add(hideout);
            }
        }
        if (candidates.isEmpty()) {
            // A tiny area: the bottom left corner is always clear of the Menu button.
            return place(random, Kind.BOTTOM_LEFT, width, height, side, area);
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
        if (visible.area() < MIN_VISIBLE * box.area() - 1e-6) {
            return null;
        }
        double tilt = kind.outX != 0 ? -kind.outX * TILT : (random.nextBoolean() ? 1 : -1) * TILT * 0.6;
        return new Hideout(kind, centre, visible, tilt);
    }

    private static double between(RandomGenerator random, double min, double max) {
        return max > min ? min + random.nextDouble() * (max - min) : (min + max) / 2;
    }
}
