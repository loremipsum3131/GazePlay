package net.gazeplay.games.towerdefense.logic;

/**
 * The JavaFX shape tests v1 used for hits and ranges ({@code Rectangle.intersects}, {@code Circle.intersects},
 * {@code Circle.contains}), in tiles. Edges that only touch do not count, as in JavaFX.
 */
public final class Geometry {

    /** An axis-aligned rectangle. */
    public record Rect(double x, double y, double width, double height) {

        /** v1 {@code Rectangle.intersects(bounds)}. */
        public boolean intersects(Rect other) {
            return other.width > 0 && other.height > 0 && width > 0 && height > 0
                && other.x < x + width && other.x + other.width > x
                && other.y < y + height && other.y + other.height > y;
        }
    }

    /** A circle. */
    public record Circle(double centerX, double centerY, double radius) {

        /** v1 {@code Circle.contains(point)}: strictly inside. */
        public boolean contains(double px, double py) {
            double dx = px - centerX;
            double dy = py - centerY;
            return radius > 0 && dx * dx + dy * dy < radius * radius;
        }

        /** v1 {@code Circle.intersects(bounds)}: the rectangle overlaps the disc. */
        public boolean intersects(Rect rect) {
            if (rect.width() <= 0 || rect.height() <= 0) {
                return false;
            }
            double nearestX = Math.clamp(centerX, rect.x(), rect.x() + rect.width());
            double nearestY = Math.clamp(centerY, rect.y(), rect.y() + rect.height());
            return contains(nearestX, nearestY);
        }

        /** v1 {@code getBoundsInLocal()} of the circle. */
        public Rect bounds() {
            return new Rect(centerX - radius, centerY - radius, 2 * radius, 2 * radius);
        }
    }

    private Geometry() {
    }
}
