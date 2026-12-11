package net.gazeplay.games.flowerofnumbers;

import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import net.gazeplay.sdk.BackgroundStyle;

import java.util.Collection;

/**
 * Pictures of numbers and words (v1 {@code createImageFromText}): the text in a 100 px font, centred in a box of
 * a fixed width so that all the numbers of a group are drawn at the same scale, black on a light background and
 * white on a dark one. Must be used on the JavaFX thread.
 */
final class TextPictures {

    /** v1: {@code new java.awt.Font(null, Font.PLAIN, 100)}, the default font. */
    private static final Font FONT = Font.font(100);

    private final Color color;

    TextPictures(BackgroundStyle style) {
        this.color = style == BackgroundStyle.LIGHT ? Color.BLACK : Color.WHITE;
    }

    /** Width of the widest of {@code texts} (v1 {@code calculateMaxIntegerSize}, {@code calculateMaxWordSize}). */
    static double maxWidth(Collection<String> texts) {
        double max = 1;
        for (String text : texts) {
            max = Math.max(max, bounds(text).getWidth());
        }
        return max;
    }

    /** Picture of {@code text}, centred in a box {@code boxWidth} wide and one line high. */
    Image render(String text, double boxWidth) {
        Text shape = new Text(text);
        shape.setFont(FONT);
        shape.setFill(color);
        shape.setTextOrigin(VPos.TOP);
        Bounds bounds = shape.getLayoutBounds();
        double width = Math.ceil(Math.max(boxWidth, 1));
        double height = Math.ceil(Math.max(bounds.getHeight(), 1));
        shape.setX((width - bounds.getWidth()) / 2);
        shape.setY(0);
        Group picture = new Group(new Rectangle(width, height, Color.TRANSPARENT), shape);
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        parameters.setViewport(new Rectangle2D(0, 0, width, height));
        return picture.snapshot(parameters, null);
    }

    private static Bounds bounds(String text) {
        Text shape = new Text(text);
        shape.setFont(FONT);
        return shape.getLayoutBounds();
    }
}
