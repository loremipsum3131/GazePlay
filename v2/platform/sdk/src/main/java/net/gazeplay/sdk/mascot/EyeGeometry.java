package net.gazeplay.sdk.mascot;

import javafx.geometry.Point2D;

import java.util.List;

/**
 * An open eye of an emotion, in the coordinates of the SVG files: its white (an ellipse and its outline width) and
 * its pupil at rest (an ellipse, with its highlights). Pure geometry: computes where the pupil may go so that it
 * always stays inside the white, whatever the outline width ({@link #MAX_OUTLINE_SCALE} counted).
 *
 * @param highlights circles {@code {cx, cy, r}} moving with the pupil
 */
record EyeGeometry(double eyeX, double eyeY, double eyeRx, double eyeRy, double eyeStroke, double pupilX,
                   double pupilY, double pupilRx, double pupilRy, List<double[]> highlights) {

    /** Largest outline scale of the view (high contrast): the pupils never cover the thicker outline either. */
    static final double MAX_OUTLINE_SCALE = 1.6;
    /** Free space kept between the pupil and the inner edge of the outline. */
    static final double MARGIN = 1;
    /** Distance (SVG units) from which a target makes the pupils reach the edge of the eye. */
    static final double FULL_REACH_DISTANCE = 120;
    private static final int SAMPLES = 48;

    EyeGeometry {
        highlights = List.copyOf(highlights);
    }

    /** Horizontal semi-axis of the inside of the white (outline and margin removed). */
    double innerRx() {
        return eyeRx - eyeStroke * MAX_OUTLINE_SCALE / 2 - MARGIN;
    }

    /** Vertical semi-axis of the inside of the white. */
    double innerRy() {
        return eyeRy - eyeStroke * MAX_OUTLINE_SCALE / 2 - MARGIN;
    }

    /** Whether the point lies inside the white (outline excluded). */
    boolean insideWhite(double x, double y) {
        double nx = (x - eyeX) / innerRx();
        double ny = (y - eyeY) / innerRy();
        return nx * nx + ny * ny <= 1 + 1e-9;
    }

    /** Whether the pupil moved by ({@code dx}, {@code dy}) from rest, with its highlights, lies inside the white. */
    boolean contains(double dx, double dy) {
        for (int i = 0; i < SAMPLES; i++) {
            double angle = 2 * Math.PI * i / SAMPLES;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            if (!insideWhite(pupilX + dx + pupilRx * cos, pupilY + dy + pupilRy * sin)) {
                return false;
            }
            for (double[] highlight : highlights) {
                if (!insideWhite(highlight[0] + dx + highlight[2] * cos, highlight[1] + dy + highlight[2] * sin)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * The move of the pupil from rest towards ({@code dx}, {@code dy}), shortened as little as needed to stay
     * inside the white (the direction is kept).
     */
    Point2D clamp(double dx, double dy) {
        if (contains(dx, dy)) {
            return new Point2D(dx, dy);
        }
        if (!contains(0, 0)) {
            return Point2D.ZERO;
        }
        double inside = 0;
        double outside = 1;
        for (int i = 0; i < 20; i++) {
            double middle = (inside + outside) / 2;
            if (contains(dx * middle, dy * middle)) {
                inside = middle;
            } else {
                outside = middle;
            }
        }
        return new Point2D(dx * inside, dy * inside);
    }

    /**
     * The move of the pupil from rest to look at ({@code x}, {@code y}) (SVG coordinates of the figure): both eyes
     * look in the same direction, from the middle of the face ({@code faceX}); far targets bring the pupil to the
     * edge of the white, near ones less.
     */
    Point2D lookAt(double faceX, double x, double y) {
        double dx = x - faceX;
        double dy = y - eyeY;
        double distance = Math.hypot(dx, dy);
        if (distance < 1e-6) {
            return clamp(eyeX - pupilX, eyeY - pupilY);
        }
        double reach = Math.min(1, distance / FULL_REACH_DISTANCE);
        double travelX = Math.max(0, innerRx() - pupilRx);
        double travelY = Math.max(0, innerRy() - pupilRy);
        double targetX = eyeX + dx / distance * reach * travelX;
        double targetY = eyeY + dy / distance * reach * travelY;
        return clamp(targetX - pupilX, targetY - pupilY);
    }
}
