package net.gazeplay.games.catchbloobloop;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * Drawing helpers of the vector backdrops: cartoon shapes with thick, rounded dark outlines and flat saturated fills,
 * like BlooBloop. Every shape is transparent to the mouse: the backdrops are never gaze targets.
 */
final class Art {

    private Art() {
    }

    /** {@code shape} filled with {@code fill}, outlined with {@code stroke} ({@code width} pixels, rounded). */
    static <S extends Shape> S paint(S shape, Paint fill, Color stroke, double width) {
        shape.setFill(fill);
        if (stroke != null && width > 0) {
            shape.setStroke(stroke);
            shape.setStrokeWidth(width);
            shape.setStrokeLineJoin(StrokeLineJoin.ROUND);
            shape.setStrokeLineCap(StrokeLineCap.ROUND);
        } else {
            shape.setStroke(null);
        }
        shape.setMouseTransparent(true);
        return shape;
    }

    /** A line of {@code width} pixels, rounded caps (eyes, smiles, stems). */
    static <S extends Shape> S line(S shape, Color colour, double width) {
        shape.setFill(null);
        shape.setStroke(colour);
        shape.setStrokeWidth(width);
        shape.setStrokeLineCap(StrokeLineCap.ROUND);
        shape.setStrokeLineJoin(StrokeLineJoin.ROUND);
        shape.setMouseTransparent(true);
        return shape;
    }

    /** A vertical gradient from {@code top} to {@code bottom}. */
    static LinearGradient vertical(Color top, Color bottom) {
        return new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE, new Stop(0, top), new Stop(1, bottom));
    }

    /** A star with {@code points} rounded branches, centred on ({@code x}, {@code y}). */
    static Polygon star(double x, double y, double outer, double innerRatio, int points) {
        Polygon star = new Polygon();
        for (int k = 0; k < points * 2; k++) {
            double r = k % 2 == 0 ? outer : outer * innerRatio;
            double angle = Math.PI / points * k - Math.PI / 2;
            star.getPoints().addAll(x + r * Math.cos(angle), y + r * Math.sin(angle));
        }
        return star;
    }

    /** A happy face: closed smiling eyes (^ ^), a smile and pink cheeks, centred on ({@code x}, {@code y}). */
    static Group face(double x, double y, double size, Color ink) {
        double eye = size * 0.12;
        Arc left = line(new Arc(x - size * 0.3, y, eye, eye, 0, 180), ink, size * 0.07);
        Arc right = line(new Arc(x + size * 0.3, y, eye, eye, 0, 180), ink, size * 0.07);
        left.setType(ArcType.OPEN);
        right.setType(ArcType.OPEN);
        Arc smile = line(new Arc(x, y + size * 0.2, size * 0.16, size * 0.14, 200, 140), ink, size * 0.07);
        smile.setType(ArcType.OPEN);
        Color pink = Color.web("#FF7C9C", 0.75);
        Ellipse cheekLeft = paint(new Ellipse(x - size * 0.52, y + size * 0.22, size * 0.13, size * 0.08), pink, null,
            0);
        Ellipse cheekRight = paint(new Ellipse(x + size * 0.52, y + size * 0.22, size * 0.13, size * 0.08), pink, null,
            0);
        return quiet(new Group(cheekLeft, cheekRight, left, right, smile));
    }

    /** A five-petal flower centred on ({@code x}, {@code y}). */
    static Group flower(double x, double y, double radius, Color petals, Color heart, Color ink) {
        Group flower = new Group();
        for (int i = 0; i < 5; i++) {
            double angle = Math.PI * 2 * i / 5 - Math.PI / 2;
            flower.getChildren().add(paint(new Circle(x + Math.cos(angle) * radius * 0.62,
                y + Math.sin(angle) * radius * 0.62, radius * 0.5), petals, ink, radius * 0.1));
        }
        flower.getChildren().add(paint(new Circle(x, y, radius * 0.36), heart, ink, radius * 0.1));
        return quiet(flower);
    }

    /** A tuft of grass standing on ({@code x}, {@code y}). */
    static Polygon tuft(double x, double y, double size, Color fill, Color ink) {
        Polygon tuft = new Polygon(
            x - size, y, x - size * 0.7, y - size * 0.9, x - size * 0.35, y - size * 0.25,
            x, y - size * 1.2, x + size * 0.35, y - size * 0.25, x + size * 0.7, y - size * 0.9, x + size, y);
        return paint(tuft, fill, ink, size * 0.12);
    }

    /** {@code group} and its content transparent to the mouse. */
    static <N extends Node> N quiet(N node) {
        node.setMouseTransparent(true);
        return node;
    }
}
