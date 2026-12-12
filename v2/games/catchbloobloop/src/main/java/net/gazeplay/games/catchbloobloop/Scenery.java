package net.gazeplay.games.catchbloobloop;

import javafx.scene.Group;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;
import net.gazeplay.games.catchbloobloop.logic.Cover;
import net.gazeplay.games.catchbloobloop.logic.Foreground;
import net.gazeplay.games.catchbloobloop.logic.Hideouts;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.GameContext;

import java.util.List;

/**
 * The backdrop of the game, in depth, entirely drawn with JavaFX shapes (sharp at any resolution): a sunny meadow by
 * day (light background style) or a garden at night (dark style), covering the whole area without being stretched,
 * behind everything ({@link SceneryArt}); foreground elements standing on the bottom, drawn above BlooBloop (he hides
 * behind them, {@link ForegroundArt}). A plain colour, and no foreground, when the backgrounds are turned off.
 * Transparent to the mouse, never gaze targets.
 */
final class Scenery {

    /** Style class of the backdrop drawing (tests). */
    static final String PICTURE_STYLE = "catchbloobloop-scenery";
    /** Property of each foreground element giving the space it covers, glow included (tests). */
    static final String COVER_KEY = "catchbloobloop.cover";
    /** Property of each foreground element giving its opaque box in the game area (tests). */
    static final String BOX_KEY = "catchbloobloop.box";
    /** Colours of the drawings (middle of their gradients): the sky above the horizon, the grass below. */
    static final Color DAY_SKY = Color.web("#2ACDF1");
    static final Color DAY_GRASS = Color.web("#74D025");
    static final Color NIGHT_SKY = Color.web("#2A1AA3");
    static final Color NIGHT_GRASS = Color.web("#4EC024");
    /** Plain colours when the backgrounds are turned off. */
    static final Color DARK_PLAIN = Color.web("#1E2B45");
    static final Color LIGHT_PLAIN = Color.web("#EAF2FA");
    /** Style class of the foreground elements (tests). */
    static final String FOREGROUND_STYLE = "catchbloobloop-foreground";

    private Scenery() {
    }

    private static boolean light(GameContext context) {
        return context.settings().backgroundStyle() == BackgroundStyle.LIGHT;
    }

    /** The scale that makes the drawing cover a {@code width} x {@code height} area. */
    private static double scale(double width, double height) {
        return Cover.scale(SceneryArt.WIDTH, SceneryArt.HEIGHT, Math.max(width, 1), Math.max(height, 1));
    }

    /** The horizon of the drawing in the area as it is now. */
    static double horizon(GameContext context) {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        double scale = scale(width, height);
        return (height - SceneryArt.HEIGHT * scale) / 2 + SceneryArt.HORIZON * SceneryArt.HEIGHT * scale;
    }

    /** The colour behind BlooBloop's centre at height {@code y} of the area (for the choice of his outline). */
    static Color backdropAt(GameContext context, double y) {
        if (!context.settings().backgroundEnabled()) {
            return light(context) ? LIGHT_PLAIN : DARK_PLAIN;
        }
        boolean sky = y < horizon(context);
        if (light(context)) {
            return sky ? DAY_SKY : DAY_GRASS;
        }
        return sky ? NIGHT_SKY : NIGHT_GRASS;
    }

    /** The foreground elements of these settings (none when the backgrounds are off). */
    static List<Foreground.Element> elements(GameContext context) {
        if (!context.settings().backgroundEnabled()) {
            return List.of();
        }
        return light(context) ? Foreground.DAY : Foreground.NIGHT;
    }

    /** The space the foreground elements cover in the game area as it is now (opaque boxes and glows). */
    static List<Hideouts.Box> covers(GameContext context) {
        return Foreground.covers(elements(context), context.widthProperty().get(), context.heightProperty().get());
    }

    /**
     * The foreground: the elements standing on the bottom of the area, laid out again when it is resized; to be
     * drawn above BlooBloop, below his gauge. Transparent to the mouse, never gaze targets.
     */
    static Group foreground(GameContext context) {
        Group group = new Group();
        group.setMouseTransparent(true);
        List<Foreground.Element> elements = elements(context);
        for (Foreground.Element element : elements) {
            Group drawing = ForegroundArt.draw(element);
            drawing.getStyleClass().add(FOREGROUND_STYLE);
            group.getChildren().add(drawing);
        }
        layOut(group, elements, context.widthProperty().get(), context.heightProperty().get());
        context.scope().listen(context.widthProperty(), (observable, before, now) -> layOut(group, elements,
            now.doubleValue(), context.heightProperty().get()));
        context.scope().listen(context.heightProperty(), (observable, before, now) -> layOut(group, elements,
            context.widthProperty().get(), now.doubleValue()));
        return group;
    }

    private static void layOut(Group group, List<Foreground.Element> elements, double width, double height) {
        List<Hideouts.Box> boxes = Foreground.layout(elements, width, height);
        for (int i = 0; i < boxes.size(); i++) {
            Group drawing = (Group) group.getChildren().get(i);
            Hideouts.Box box = boxes.get(i);
            // Maps the bounds the drawing really draws (glows aside) exactly onto its box: what the game reasons with
            // (hiding places, gaze targets) is what the player sees.
            javafx.geometry.Bounds drawn = ForegroundArt.opaqueBounds(drawing);
            drawing.setLayoutX(box.x());
            drawing.setLayoutY(box.y());
            drawing.getTransforms().setAll(new Scale(box.width() / drawn.getWidth(), box.height() / drawn.getHeight(), 0,
                0), new javafx.scene.transform.Translate(-drawn.getMinX(), -drawn.getMinY()));
            drawing.getProperties().put(BOX_KEY, box);
            drawing.getProperties().put(COVER_KEY, Foreground.covers(List.of(elements.get(i)), width, height)
                .getFirst());
        }
    }

    /** Adds the backdrop to the bottom of the game area. */
    static void addTo(GameContext context) {
        Pane root = context.root();
        Rectangle plain = new Rectangle();
        plain.widthProperty().bind(context.widthProperty());
        plain.heightProperty().bind(context.heightProperty());
        plain.setFill(light(context) ? LIGHT_PLAIN : DARK_PLAIN);
        plain.setMouseTransparent(true);
        root.getChildren().addFirst(plain);
        if (!context.settings().backgroundEnabled()) {
            return;
        }
        Group art = SceneryArt.backdrop(context, light(context), context.settings().mascot().reducedMotion());
        Group picture = new Group(art);
        picture.getStyleClass().add(PICTURE_STYLE);
        picture.setMouseTransparent(true);
        fit(picture, art, context.widthProperty().get(), context.heightProperty().get());
        context.scope().listen(context.widthProperty(),
            (observable, before, now) -> fit(picture, art, now.doubleValue(), context.heightProperty().get()));
        context.scope().listen(context.heightProperty(),
            (observable, before, now) -> fit(picture, art, context.widthProperty().get(), now.doubleValue()));
        root.getChildren().add(1, picture);
    }

    /** Scales the drawing to cover the area (centred, cut at the edges, never stretched) and clips it to the area. */
    private static void fit(Group picture, Group art, double width, double height) {
        double scale = scale(width, height);
        art.getTransforms().setAll(new Scale(scale, scale, 0, 0));
        art.setLayoutX((width - SceneryArt.WIDTH * scale) / 2);
        art.setLayoutY((height - SceneryArt.HEIGHT * scale) / 2);
        picture.setClip(new Rectangle(0, 0, width, height));
    }
}
