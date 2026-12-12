package net.gazeplay.app;

import javafx.scene.Group;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;

/**
 * The drawn picture of "Let's sing" (ADR-0017): two beamed notes on a coloured card, for the home tile and for a
 * video whose picture is not (yet) downloaded. Drawn with shapes: no font needs the note character.
 */
final class SingPictures {

    private SingPictures() {
    }

    /** A card of {@code width} x {@code height} with two notes at its centre. */
    static StackPane notes(double width, double height) {
        double size = Math.min(width, height) * 0.7;
        double head = size * 0.16;
        double stem = size * 0.62;
        double gap = size * 0.46;
        Color ink = Color.web("#2B1B5A");
        Ellipse left = new Ellipse(0, stem, head * 1.25, head);
        Ellipse right = new Ellipse(gap, stem - head * 0.6, head * 1.25, head);
        left.setRotate(-20);
        right.setRotate(-20);
        double stemWidth = head * 0.28;
        Rectangle leftStem = new Rectangle(head * 1.1 - stemWidth, 0, stemWidth, stem);
        Rectangle rightStem = new Rectangle(gap + head * 1.1 - stemWidth, -head * 0.6, stemWidth, stem);
        Polygon beam = new Polygon(
            head * 1.1 - stemWidth, 0,
            gap + head * 1.1, -head * 0.6,
            gap + head * 1.1, -head * 0.6 + head * 0.7,
            head * 1.1 - stemWidth, head * 0.7);
        for (javafx.scene.shape.Shape shape : new javafx.scene.shape.Shape[] {left, right, leftStem, rightStem, beam}) {
            shape.setFill(ink);
        }
        Group notes = new Group(left, right, leftStem, rightStem, beam);
        StackPane card = new StackPane(notes);
        card.getStyleClass().add("sing-picture");
        card.setMinSize(width, height);
        card.setPrefSize(width, height);
        card.setMaxSize(width, height);
        return card;
    }
}
