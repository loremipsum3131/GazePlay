package net.gazeplay.sdk.mascot;

import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import java.util.Objects;

/**
 * One shape of a mascot SVG file, immutable: its geometry, its fixed paints (the colours of the file) and its
 * paint roles. Each {@link MascotView} builds its own JavaFX nodes from it ({@link #toNode()}).
 *
 * @param pathData   {@code d} of a {@link Kind#PATH} (validated: commands {@code M Q C L Z} only), else null
 * @param cx         centre of an ellipse or circle; for a path, centre of the box of its points
 * @param rx         horizontal radius (circle: its radius); for a path, half the width of the box of its points
 * @param fill       fixed fill, or null for {@code none}
 * @param stroke     fixed stroke, or null for {@code none}
 * @param fillRole   {@code data-fill-role}, or null: the fill keeps its fixed colour
 * @param strokeRole {@code data-stroke-role}, or null: the stroke keeps its fixed colour
 */
record SvgShape(Kind kind, String id, String pathData, double cx, double cy, double rx, double ry, Color fill,
                Color stroke, double strokeWidth, StrokeLineCap lineCap, StrokeLineJoin lineJoin, PaintRole fillRole,
                PaintRole strokeRole) {

    /** The supported elements. */
    enum Kind { PATH, ELLIPSE, CIRCLE }

    SvgShape {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(lineCap, "lineCap");
        Objects.requireNonNull(lineJoin, "lineJoin");
        if (kind == Kind.PATH) {
            Objects.requireNonNull(pathData, "pathData");
        }
    }

    /** A new JavaFX node with the geometry and the fixed paints of this shape (roles are applied by the view). */
    Shape toNode() {
        Shape shape = switch (kind) {
            case PATH -> {
                SVGPath path = new SVGPath();
                path.setContent(pathData);
                yield path;
            }
            case ELLIPSE -> new Ellipse(cx, cy, rx, ry);
            case CIRCLE -> new Circle(cx, cy, rx);
        };
        if (id != null) {
            shape.setId(id);
        }
        shape.setFill(fill);
        shape.setStroke(stroke);
        shape.setStrokeWidth(strokeWidth);
        shape.setStrokeLineCap(lineCap);
        shape.setStrokeLineJoin(lineJoin);
        return shape;
    }

    /** Whether this shape is an ellipse (or circle) painted with {@code role}. */
    boolean isEllipseWithFill(PaintRole role) {
        return (kind == Kind.ELLIPSE || kind == Kind.CIRCLE) && fillRole == role;
    }
}
