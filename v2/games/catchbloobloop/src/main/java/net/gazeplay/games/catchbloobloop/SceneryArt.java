package net.gazeplay.games.catchbloobloop;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.Shape;
import javafx.util.Duration;
import net.gazeplay.sdk.GameContext;

/**
 * The backdrops drawn with JavaFX shapes (sharp at any resolution, like BlooBloop), in a design space of
 * {@value #WIDTH} x {@value #HEIGHT} that {@link Scenery} scales to cover the game area: a sunny meadow by day (sky,
 * rainbow, smiling clouds and sun, hills with round doors, grass and flowers) and a garden at night (sky, stars,
 * planets, sleeping moon, violet and turquoise hills, grass). The only movements are slow and optional: the sun's rays
 * turn (one turn a minute), the stars twinkle softly (a 4 s cycle); none with reduced motion. Animations are owned by
 * the game's scope.
 */
final class SceneryArt {

    static final double WIDTH = 1920;
    static final double HEIGHT = 1080;
    /** Horizon of the drawings (the meadow below), as a fraction of the height. */
    static final double HORIZON = 0.6;

    private static final Color DAY_INK = Color.web("#2F6E24");
    private static final Color NIGHT_INK = Color.web("#1C0F55");

    private SceneryArt() {
    }

    /** The backdrop of these settings (day for the light background style, night for the dark one). */
    static Group backdrop(GameContext context, boolean day, boolean reducedMotion) {
        return day ? day(context, reducedMotion) : night(context, reducedMotion);
    }

    // ------------------------------------------------------------------------------------------------ day

    private static Group day(GameContext context, boolean reducedMotion) {
        Group art = new Group();
        art.getChildren().add(Art.paint(new Rectangle(0, 0, WIDTH, HEIGHT),
            Art.vertical(Color.web("#00B4EC"), Color.web("#7CF0FB")), null, 0));
        art.getChildren().add(rainbow());
        art.getChildren().addAll(cloud(300, 220, 1.0), cloud(880, 330, 0.72), cloud(1180, 240, 0.86));
        art.getChildren().add(hill("M0 590 C 230 500 460 500 700 590 C 920 510 1150 500 1360 590 C 1560 505 1760 505"
            + " 1920 575 L1920 760 L0 760 Z", Color.web("#9BDF62")));
        art.getChildren().add(hill("M0 640 C 190 560 430 560 640 655 L1280 655 C 1490 560 1730 560 1920 635"
            + " L1920 780 L0 780 Z", Color.web("#6FCF35")));
        art.getChildren().addAll(door(330, 612), door(1610, 612));
        art.getChildren().add(Art.paint(path("M0 690 C 500 652 1400 652 1920 690 L1920 1080 L0 1080 Z"),
            Art.vertical(Color.web("#8BE22F"), Color.web("#5CBE1A")), DAY_INK, 6));
        Color tuft = Color.web("#57B52A");
        art.getChildren().addAll(Art.tuft(620, 905, 26, tuft, DAY_INK), Art.tuft(1180, 965, 30, tuft, DAY_INK),
            Art.tuft(930, 790, 20, tuft, DAY_INK), Art.tuft(1480, 840, 22, tuft, DAY_INK));
        art.getChildren().addAll(
            Art.flower(760, 860, 16, Color.web("#FF7FB0"), Color.web("#FFD93D"), DAY_INK),
            Art.flower(1320, 920, 14, Color.web("#FFE14D"), Color.web("#FF9F2E"), DAY_INK),
            Art.flower(1050, 815, 12, Color.web("#FFFFFF"), Color.web("#FFD93D"), DAY_INK));
        // The sun last (nothing overlaps it): its turning rays never redraw the cached rest.
        return Art.quiet(new Group(cached(art), sun(context, 1690, 175, reducedMotion)));
    }

    private static Group rainbow() {
        String[] bands = {"#FF8FA3", "#FFB46B", "#FFE66E", "#93E58C", "#7FC9FF", "#B79CFF"};
        Group rainbow = new Group();
        for (int i = 0; i < bands.length; i++) {
            double radius = 455 - i * 26;
            Arc band = Art.line(new Arc(760, 690, radius, radius * 0.9, 0, 180), Color.web(bands[i]), 27);
            band.setType(ArcType.OPEN);
            band.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.BUTT);
            rainbow.getChildren().add(band);
        }
        rainbow.setOpacity(0.9);
        return Art.quiet(rainbow);
    }

    /** A smiling cloud: merged circles with a soft blue outline. */
    private static Group cloud(double x, double y, double scale) {
        Rectangle base = new Rectangle(-135, 15, 285, 62);
        base.setArcWidth(62);
        base.setArcHeight(62);
        Shape body = new Circle(-80, 15, 55);
        for (Shape part : new Shape[] {new Circle(-15, -25, 72), new Circle(55, 0, 60), new Circle(105, 25, 45),
            base}) {
            body = Shape.union(body, part);
        }
        Art.paint(body, Color.web("#F4FBFF"), Color.web("#5E9BCF"), 6);
        Group cloud = new Group(body, Art.face(0, 20, 70, Color.web("#2B3550")));
        cloud.setLayoutX(x);
        cloud.setLayoutY(y);
        cloud.setScaleX(scale);
        cloud.setScaleY(scale);
        return Art.quiet(cloud);
    }

    /** The smiling sun, its rays turning very slowly (not with reduced motion). */
    private static Group sun(GameContext context, double x, double y, boolean reducedMotion) {
        Color ink = Color.web("#D8890E");
        Group rays = new Group();
        for (int i = 0; i < 12; i++) {
            Polygon ray = new Polygon(-22, -118, 22, -118, 0, -178);
            ray.setRotate(0);
            ray.getTransforms().add(new javafx.scene.transform.Rotate(i * 30, 0, 0));
            rays.getChildren().add(Art.paint(ray, Color.web("#FFD43B"), ink, 7));
        }
        Circle disk = Art.paint(new Circle(0, 0, 112), new RadialGradient(0, 0, -0.25, -0.3, 1.1, true,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#FFF59A")), new Stop(1, Color.web("#FFC92B"))), ink, 7);
        Color face = Color.web("#6B2E0E");
        Arc eyeLeft = Art.line(new Arc(-38, -18, 15, 13, 0, 180), face, 7);
        Arc eyeRight = Art.line(new Arc(38, -18, 15, 13, 0, 180), face, 7);
        eyeLeft.setType(ArcType.OPEN);
        eyeRight.setType(ArcType.OPEN);
        Arc mouth = Art.paint(new Arc(0, 22, 36, 34, 180, 180), Color.web("#7A2A14"), face, 5);
        mouth.setType(ArcType.CHORD);
        Ellipse tongue = Art.paint(new Ellipse(0, 46, 15, 8), Color.web("#FF7B8E"), null, 0);
        Color pink = Color.web("#FF7C7C", 0.7);
        Group sun = new Group(rays, cached(new Group(disk, eyeLeft, eyeRight, mouth, tongue,
            Art.paint(new Ellipse(-70, 18, 17, 11), pink, null, 0), Art.paint(new Ellipse(70, 18, 17, 11), pink, null,
                0))));
        sun.setLayoutX(x);
        sun.setLayoutY(y);
        if (!reducedMotion) {
            // 1.5 degrees every quarter of a second: a slow turn that redraws the rays 4 times a second only.
            Timeline turn = steps(rays.rotateProperty(), 0, 360, Duration.seconds(60), 240);
            context.scope().animate(turn).play();
        }
        return Art.quiet(sun);
    }

    private static Shape hill(String data, Color fill) {
        return Art.paint(path(data), fill, DAY_INK, 6);
    }

    /** A little round door in a hill. */
    private static Group door(double x, double y) {
        Color ink = Color.web("#5A2E12");
        Circle frame = Art.paint(new Circle(x, y, 38), Color.web("#F2C95E"), ink, 5);
        Circle wood = Art.paint(new Circle(x, y, 28), Color.web("#B06A31"), ink, 4);
        Line plank = Art.line(new Line(x, y - 26, x, y + 26), ink, 3);
        Circle knob = Art.paint(new Circle(x + 14, y + 4, 4.5), Color.web("#F2C95E"), ink, 2);
        Rectangle ground = Art.paint(new Rectangle(x - 44, y + 22, 88, 30), Color.web("#6FCF35"), null, 0);
        return Art.quiet(new Group(frame, wood, plank, knob, ground));
    }

    // ------------------------------------------------------------------------------------------------ night

    private static Group night(GameContext context, boolean reducedMotion) {
        Group art = new Group();
        art.getChildren().add(Art.paint(new Rectangle(0, 0, WIDTH, HEIGHT),
            Art.vertical(Color.web("#170874"), Color.web("#3D2CD2")), null, 0));
        Color ink = Color.web("#C9840F");
        Group stars = new Group();
        Group twinkling = new Group();
        double[][] big = {{260, 110, 42}, {860, 130, 38}, {1230, 205, 30}, {560, 300, 34}, {1490, 340, 28},
            {120, 420, 24}, {1060, 420, 22}};
        for (int i = 0; i < big.length; i++) {
            Polygon star = Art.paint(Art.star(big[i][0], big[i][1], big[i][2], 0.48, 5), Color.web("#FFD84A"), ink, 6);
            (i % 2 == 0 ? stars : twinkling).getChildren().add(star);
        }
        double[][] small = {{420, 175}, {1010, 255}, {700, 85}, {1360, 95}, {1590, 260}, {330, 360}, {1760, 420},
            {80, 220}, {1200, 330}};
        for (int i = 0; i < small.length; i++) {
            Polygon sparkle = Art.paint(Art.star(small[i][0], small[i][1], 12, 0.3, 4), Color.web("#FFF4B0"), null,
                0);
            (i % 2 == 0 ? twinkling : stars).getChildren().add(sparkle);
        }
        art.getChildren().add(stars);
        if (!reducedMotion) {
            // A soft twinkle: half of the stars fade a little and back, once every 4 s (a movement, never a flash).
            // In small steps (5 a second), so that the sky is not redrawn at every frame.
            Timeline twinkle = steps(twinkling.opacityProperty(), 1, 0.7, Duration.seconds(2), 10);
            twinkle.setAutoReverse(true);
            context.scope().animate(twinkle).play();
        }
        art.getChildren().addAll(stripedPlanet(640, 160), ringedPlanet(1350, 190), moon(1680, 170));
        art.getChildren().add(Art.paint(path("M0 600 C 240 520 470 520 720 610 C 930 530 1160 520 1380 605"
            + " C 1580 520 1770 520 1920 590 L1920 760 L0 760 Z"), Color.web("#9A5CEB"), NIGHT_INK, 6));
        art.getChildren().add(Art.paint(path("M0 650 C 260 590 520 600 760 665 C 1000 600 1280 600 1500 660"
            + " C 1680 610 1820 610 1920 640 L1920 790 L0 790 Z"), Color.web("#22B7B1"), NIGHT_INK, 6));
        art.getChildren().add(Art.paint(path("M0 700 C 500 662 1400 662 1920 700 L1920 1080 L0 1080 Z"),
            Art.vertical(Color.web("#5FD82B"), Color.web("#3DA81C")), Color.web("#1F6A14"), 6));
        Color tuft = Color.web("#3FAE22");
        art.getChildren().addAll(Art.tuft(640, 910, 26, tuft, Color.web("#1F6A14")),
            Art.tuft(1220, 960, 30, tuft, Color.web("#1F6A14")), Art.tuft(950, 800, 20, tuft,
                Color.web("#1F6A14")));
        // The twinkling stars last (in the sky, over nothing else): their fading never redraws the cached rest.
        return Art.quiet(new Group(cached(art), cached(twinkling)));
    }

    /** A pink planet with lighter stripes. */
    private static Group stripedPlanet(double x, double y) {
        Color ink = Color.web("#6E1450");
        Circle body = Art.paint(new Circle(x, y, 46), Color.web("#E84AA8"), ink, 6);
        Group stripes = new Group(Art.line(path("M" + (x - 44) + " " + (y - 10) + " Q " + x + " " + (y - 30) + " "
                + (x + 44) + " " + (y - 14)), Color.web("#FF9BD6"), 9),
            Art.line(path("M" + (x - 44) + " " + (y + 14) + " Q " + x + " " + (y - 4) + " " + (x + 44) + " "
                + (y + 10)), Color.web("#FF9BD6"), 9));
        stripes.setClip(new Circle(x, y, 42));
        return Art.quiet(new Group(body, stripes));
    }

    /** A turquoise planet with a pink ring. */
    private static Group ringedPlanet(double x, double y) {
        Color ink = Color.web("#124F5E");
        Color ring = Color.web("#F06AC0");
        Arc back = Art.line(new Arc(x, y, 80, 20, 0, 180), ring, 9);
        back.setType(ArcType.OPEN);
        Circle body = Art.paint(new Circle(x, y, 40), Color.web("#3FCBE2"), ink, 6);
        Circle spot = Art.paint(new Circle(x - 12, y - 14, 8), Color.web("#2BA6C4"), null, 0);
        Arc front = Art.line(new Arc(x, y, 80, 20, 180, 180), ring, 9);
        front.setType(ArcType.OPEN);
        Group planet = new Group(back, body, spot, front);
        planet.setRotate(-15);
        return Art.quiet(planet);
    }

    /** The sleeping crescent moon. */
    private static Group moon(double x, double y) {
        Shape crescent = Shape.subtract(new Circle(x, y, 130), new Circle(x - 70, y - 45, 118));
        Art.paint(crescent, new RadialGradient(0, 0, 0.6, 0.6, 0.9, true, CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#FFF38A")), new Stop(1, Color.web("#FFD43A"))), Color.web("#C9840F"), 7);
        Color face = Color.web("#6B3A0E");
        Arc eyeOne = Art.line(new Arc(x + 52, y + 18, 13, 9, 180, 180), face, 6);
        Arc eyeTwo = Art.line(new Arc(x + 92, y + 4, 12, 8, 180, 180), face, 6);
        eyeOne.setType(ArcType.OPEN);
        eyeTwo.setType(ArcType.OPEN);
        Arc smile = Art.line(new Arc(x + 78, y + 46, 16, 12, 200, 140), face, 6);
        smile.setType(ArcType.OPEN);
        Ellipse cheek = Art.paint(new Ellipse(x + 108, y + 38, 12, 8), Color.web("#FF8A8A", 0.7), null, 0);
        return Art.quiet(new Group(crescent, eyeOne, eyeTwo, smile, cheek));
    }

    /**
     * An endless animation of {@code property} from {@code from} to {@code to} over {@code duration}, in
     * {@code count} even steps (eased for an opacity going back and forth): slow movements that only change, and so
     * redraw, a few times a second instead of at every frame.
     */
    private static Timeline steps(javafx.beans.value.WritableValue<Number> property, double from, double to,
                                  Duration duration, int count) {
        Timeline timeline = new Timeline();
        for (int i = 0; i <= count; i++) {
            double t = (double) i / count;
            double eased = count > 20 ? t : t * t * (3 - 2 * t);
            timeline.getKeyFrames().add(new KeyFrame(duration.multiply(t),
                new KeyValue(property, from + (to - from) * eased, Interpolator.DISCRETE)));
        }
        timeline.setCycleCount(Animation.INDEFINITE);
        return timeline;
    }

    /**
     * {@code group} drawn once into a bitmap and reused while it does not change: the static parts of the backdrops
     * are not redrawn at every frame. Quality hint: the bitmap is drawn again at a new scale, so it stays sharp.
     */
    static Group cached(Group group) {
        group.setCache(true);
        group.setCacheHint(javafx.scene.CacheHint.QUALITY);
        return group;
    }

    static SVGPath path(String data) {
        SVGPath path = new SVGPath();
        path.setContent(data);
        path.setMouseTransparent(true);
        return path;
    }
}
