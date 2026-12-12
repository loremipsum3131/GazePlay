package net.gazeplay.games.catchbloobloop;

import javafx.geometry.Bounds;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.transform.Scale;
import net.gazeplay.games.catchbloobloop.logic.Foreground;

import java.util.ArrayList;
import java.util.List;

/**
 * The foreground elements drawn with JavaFX shapes: by day a flowery bush, a lollipop and red and blue spotted
 * mushrooms; at night glowing turquoise and pink mushrooms, a violet rock with flowers and a bush with glowing bells.
 * Each drawing is fitted exactly to a design box of {@value #DESIGN_HEIGHT} pixels high and
 * {@link Foreground.Element#aspect()} times as wide: its outline (glows excepted) is the opaque box that BlooBloop
 * hides behind.
 */
final class ForegroundArt {

    /** Property of a fitted drawing: width / height of the drawing before it was fitted (tests). */
    static final String NATURAL_ASPECT_KEY = "catchbloobloop.naturalAspect";
    /** Height of the design box of every element. */
    static final double DESIGN_HEIGHT = 400;

    private ForegroundArt() {
    }

    /** The drawing of {@code element}, in its design box ({@code aspect} x 400 by 400, from the origin). */
    static Group draw(Foreground.Element element) {
        List<Node> glowing = new ArrayList<>();
        Group art = switch (element.id()) {
            case "day-bush" -> dayBush();
            case "day-lollipop" -> lollipop();
            case "day-mushrooms" -> dayMushrooms();
            case "night-mushrooms" -> nightMushrooms(glowing);
            case "night-rock" -> rock();
            case "night-bush" -> nightBush(glowing);
            default -> throw new IllegalArgumentException("No drawing for " + element.id());
        };
        Group fitted = fit(art, element.aspect() * DESIGN_HEIGHT, DESIGN_HEIGHT);
        // Glows after the fitting: they are not part of the opaque box.
        for (Node node : glowing) {
            node.setEffect(glow((Color) node.getProperties().get(Color.class)));
        }
        // Static: drawn once (glows included), not at every frame. Wrapped: the fitting scale of the drawing stays
        // on the inner group, the scale of the area goes on this one (it must never replace the fitting).
        Group drawing = new Group(SceneryArt.cached(fitted));
        drawing.getProperties().put(NATURAL_ASPECT_KEY, fitted.getProperties().get(NATURAL_ASPECT_KEY));
        return Art.quiet(drawing);
    }

    /**
     * The bounds {@code drawing} really draws, glows set aside (they are not part of the opaque box), in its own
     * coordinates. JavaFX thread.
     */
    static Bounds opaqueBounds(Group drawing) {
        java.util.Map<Node, javafx.scene.effect.Effect> effects = new java.util.HashMap<>();
        collectEffects(drawing, effects);
        effects.keySet().forEach(node -> node.setEffect(null));
        Bounds bounds = drawing.getBoundsInLocal();
        effects.forEach(Node::setEffect);
        return bounds;
    }

    private static void collectEffects(Node node, java.util.Map<Node, javafx.scene.effect.Effect> effects) {
        if (node.getEffect() != null) {
            effects.put(node, node.getEffect());
        }
        if (node instanceof javafx.scene.Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> collectEffects(child, effects));
        }
    }

    /** {@code art} scaled and moved so that its bounds are exactly (0, 0, width, height). */
    static Group fit(Group art, double width, double height) {
        Bounds bounds = art.getBoundsInLocal();
        art.setTranslateX(-bounds.getMinX());
        art.setTranslateY(-bounds.getMinY());
        Group fitted = new Group(art);
        fitted.getTransforms().add(new Scale(width / bounds.getWidth(), height / bounds.getHeight(), 0, 0));
        fitted.getProperties().put(NATURAL_ASPECT_KEY, bounds.getWidth() / bounds.getHeight());
        return fitted;
    }

    private static DropShadow glow(Color colour) {
        DropShadow glow = new DropShadow(28, colour);
        glow.setSpread(0.25);
        return glow;
    }

    private static <N extends Node> N glowing(N node, Color colour, List<Node> glowing) {
        node.getProperties().put(Color.class, colour);
        glowing.add(node);
        return node;
    }

    private static Shape blob(double[][] circles, Rectangle base, Paint fill, Color ink, double width) {
        Shape blob = base;
        for (double[] c : circles) {
            blob = Shape.union(blob, new Circle(c[0], c[1], c[2]));
        }
        return Art.paint(blob, fill, ink, width);
    }

    private static Shape grass(double left, double right, double bottom, double height, Color fill, Color ink) {
        Shape grass = new Rectangle(left, bottom - height * 0.3, right - left, height * 0.3);
        int blades = (int) Math.max(3, (right - left) / 30);
        for (int i = 0; i <= blades; i++) {
            double x = left + (right - left) * i / blades;
            double h = height * (i % 2 == 0 ? 1 : 0.7);
            grass = Shape.union(grass, new javafx.scene.shape.Polygon(x - 14, bottom, x, bottom - h, x + 14, bottom));
        }
        return Art.paint(grass, fill, ink, 5);
    }

    // ------------------------------------------------------------------------------------------------ day

    private static Group dayBush() {
        Color ink = Color.web("#245E1A");
        Shape bush = blob(new double[][] {{90, 250, 85}, {180, 160, 105}, {290, 220, 95}, {75, 315, 70},
            {320, 310, 72}, {200, 280, 110}}, new Rectangle(20, 300, 355, 95), Art.vertical(Color.web("#6BD145"),
            Color.web("#3E9F2B")), ink, 9);
        Group bush1 = new Group(bush);
        double[][] leaves = {{140, 120}, {260, 150}, {60, 240}, {330, 250}};
        for (double[] leaf : leaves) {
            Ellipse ellipse = Art.paint(new Ellipse(leaf[0], leaf[1], 22, 12), Color.web("#8BE35E"), ink, 4);
            ellipse.setRotate(-30);
            bush1.getChildren().add(ellipse);
        }
        bush1.getChildren().addAll(
            Art.flower(120, 210, 26, Color.web("#FF6FA8"), Color.web("#FFD93D"), ink),
            Art.flower(240, 130, 24, Color.web("#FFD93D"), Color.web("#FF9F2E"), ink),
            Art.flower(300, 280, 25, Color.web("#FF6FA8"), Color.web("#FFD93D"), ink),
            Art.flower(160, 320, 23, Color.web("#FFD93D"), Color.web("#FF9F2E"), ink),
            Art.flower(220, 240, 20, Color.web("#FFFFFF"), Color.web("#FFD93D"), ink));
        return bush1;
    }

    private static Group lollipop() {
        Color ink = Color.web("#9C1050");
        Rectangle stick = Art.paint(new Rectangle(176, 300, 34, 240), Art.vertical(Color.web("#C47A3D"),
            Color.web("#8E5226")), Color.web("#4E2A10"), 7);
        stick.setArcWidth(20);
        stick.setArcHeight(20);
        Circle candy = Art.paint(new Circle(193, 190, 178), Color.web("#FFF4F8"), ink, 10);
        Polyline spiral = new Polyline();
        // Inside the candy (its outer turn and stroke never reach the outline): the bounds never depend on the clip.
        for (double t = 0; t < Math.PI * 6.3; t += 0.08) {
            double r = 8 + 23 * t / Math.PI;
            spiral.getPoints().addAll(193 + r * Math.cos(t), 190 + r * Math.sin(t));
        }
        Art.line(spiral, Color.web("#F0448A"), 30);
        Ellipse shine = Art.paint(new Ellipse(120, 110, 34, 18), Color.web("#FFFFFF", 0.85), null, 0);
        shine.setRotate(-35);
        Shape grass = grass(120, 266, 560, 52, Color.web("#6CCF3A"), Color.web("#2E6B1E"));
        return new Group(stick, candy, spiral, shine, grass);
    }

    private static Group dayMushrooms() {
        Color ink = Color.web("#5E140F");
        Rectangle stem = Art.paint(new Rectangle(125, 175, 100, 215), Art.vertical(Color.web("#FFF3DC"),
            Color.web("#EBCFA4")), Color.web("#7A5A3A"), 8);
        stem.setArcWidth(60);
        stem.setArcHeight(60);
        Shape cap = Art.paint(SceneryArt.path("M 10 190 C 10 30 345 30 345 190 Q 178 222 10 190 Z"),
            Art.vertical(Color.web("#FF4A3D"), Color.web("#D12A22")), ink, 9);
        Group spots = new Group(
            Art.paint(new Circle(95, 120, 30), Color.WHITE, null, 0), Art.paint(new Circle(190, 80, 36), Color.WHITE,
                null, 0), Art.paint(new Circle(280, 135, 26), Color.WHITE, null, 0),
            Art.paint(new Circle(170, 165, 17), Color.WHITE, null, 0));
        Color blueInk = Color.web("#13306E");
        Rectangle smallStem = Art.paint(new Rectangle(300, 300, 56, 95), Color.web("#FFF3DC"), Color.web("#7A5A3A"), 7);
        smallStem.setArcWidth(30);
        smallStem.setArcHeight(30);
        Shape smallCap = Art.paint(SceneryArt.path("M 245 315 C 245 220 410 220 410 315 Q 328 332 245 315 Z"),
            Art.vertical(Color.web("#4A93FF"), Color.web("#2366D6")), blueInk, 8);
        Group smallSpots = new Group(Art.paint(new Circle(300, 270, 15), Color.WHITE, null, 0),
            Art.paint(new Circle(355, 262, 18), Color.WHITE, null, 0));
        Shape grass = grass(40, 410, 410, 60, Color.web("#6CCF3A"), Color.web("#2E6B1E"));
        return new Group(stem, cap, spots, smallStem, smallCap, smallSpots, grass);
    }

    // ------------------------------------------------------------------------------------------------ night

    private static Group nightMushrooms(List<Node> glowing) {
        Color ink = Color.web("#0D4F57");
        Rectangle stem = Art.paint(new Rectangle(110, 180, 90, 200), Art.vertical(Color.web("#E6FFFF"),
            Color.web("#9FE8F0")), ink, 8);
        stem.setArcWidth(60);
        stem.setArcHeight(60);
        Shape cap = glowing(Art.paint(SceneryArt.path("M 5 195 C 5 30 305 30 305 195 Q 155 225 5 195 Z"),
            Art.vertical(Color.web("#6FF5F5"), Color.web("#22C6D2")), ink, 9), Color.web("#7FFFFF", 0.8), glowing);
        Group spots = new Group(Art.paint(new Circle(85, 120, 26), Color.web("#C9FFFF"), null, 0),
            Art.paint(new Circle(170, 85, 30), Color.web("#C9FFFF"), null, 0),
            Art.paint(new Circle(250, 135, 22), Color.web("#C9FFFF"), null, 0));
        Color pinkInk = Color.web("#7A1050");
        Rectangle smallStem = Art.paint(new Rectangle(232, 300, 46, 90), Color.web("#FFE3F4"), pinkInk, 6);
        smallStem.setArcWidth(26);
        smallStem.setArcHeight(26);
        Shape smallCap = glowing(Art.paint(SceneryArt.path("M 190 312 C 190 232 322 232 322 312 Q 256 328 190 312 Z"),
            Art.vertical(Color.web("#FF8AD6"), Color.web("#E0409E")), pinkInk, 7), Color.web("#FF9BE0", 0.8),
            glowing);
        Group smallSpots = new Group(Art.paint(new Circle(236, 276, 11), Color.web("#FFD6F0"), null, 0),
            Art.paint(new Circle(280, 268, 13), Color.web("#FFD6F0"), null, 0));
        Shape grass = grass(20, 330, 400, 56, Color.web("#4CC636"), Color.web("#1F6A14"));
        return new Group(stem, cap, spots, smallStem, smallCap, smallSpots, grass);
    }

    private static Group rock() {
        Color ink = Color.web("#3A136E");
        Shape stone = Art.paint(SceneryArt.path("M 20 260 C 0 140 110 25 215 30 C 330 36 372 150 350 260 Z"),
            Art.vertical(Color.web("#B26BF0"), Color.web("#6A2BB6")), ink, 9);
        Ellipse shine = Art.paint(new Ellipse(150, 95, 55, 22), Color.web("#FFFFFF", 0.3), null, 0);
        shine.setRotate(-20);
        Shape grass = grass(60, 330, 262, 46, Color.web("#33C2A8"), Color.web("#0F6457"));
        Group flowers = new Group(Art.flower(170, 205, 22, Color.web("#FFD93D"), Color.web("#FF9F2E"), ink),
            Art.flower(120, 222, 17, Color.web("#FF7FB0"), Color.web("#FFD93D"), ink),
            Art.flower(230, 220, 15, Color.web("#FF7FB0"), Color.web("#FFD93D"), ink));
        return new Group(stone, shine, grass, flowers);
    }

    private static Group nightBush(List<Node> glowing) {
        Color ink = Color.web("#0C3A1C");
        Shape bush = blob(new double[][] {{95, 230, 90}, {210, 140, 110}, {320, 210, 95}, {80, 290, 70},
            {340, 290, 72}, {215, 250, 115}}, new Rectangle(20, 280, 375, 70), Art.vertical(Color.web("#2C8A4A"),
            Color.web("#165E30")), ink, 9);
        Group art = new Group(bush);
        double[][] bells = {{130, 190}, {250, 120}, {320, 240}};
        for (double[] bell : bells) {
            art.getChildren().add(Art.line(SceneryArt.path("M " + (bell[0] - 30) + " " + (bell[1] - 60) + " Q "
                + bell[0] + " " + (bell[1] - 90) + " " + bell[0] + " " + (bell[1] - 30)), Color.web("#58C45A"), 7));
            Shape cup = Art.paint(SceneryArt.path("M " + (bell[0] - 26) + " " + (bell[1] + 20) + " C "
                    + (bell[0] - 30) + " " + (bell[1] - 30) + " " + (bell[0] + 30) + " " + (bell[1] - 30) + " "
                    + (bell[0] + 26) + " " + (bell[1] + 20) + " Q " + bell[0] + " " + (bell[1] + 30) + " "
                    + (bell[0] - 26) + " " + (bell[1] + 20) + " Z"),
                Art.vertical(Color.web("#FFC27A"), Color.web("#FF7A5C")), Color.web("#7A2A10"), 5);
            art.getChildren().add(glowing(cup, Color.web("#FFB070", 0.85), glowing));
            art.getChildren().add(Art.paint(new Circle(bell[0], bell[1] + 26, 6), Color.web("#FFF1A8"), null, 0));
        }
        return art;
    }
}
