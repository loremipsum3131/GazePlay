package net.gazeplay.games.catchbloobloop;

import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.catchbloobloop.logic.Cover;
import net.gazeplay.games.catchbloobloop.logic.Foreground;
import net.gazeplay.games.catchbloobloop.logic.Hideouts;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.GameContext;

import java.util.List;

/**
 * The backdrop of the game, in depth: a clear meadow by day (light background style) or a garden at night (dark
 * style), covering the whole area without being stretched, behind everything; cut-out foreground elements standing on
 * the bottom, drawn above BlooBloop (he hides behind them). A plain colour, and no foreground, when the backgrounds are
 * turned off. Transparent to the mouse, never gaze targets.
 */
final class Scenery {

    /** Style class of the picture (tests). */
    static final String PICTURE_STYLE = "catchbloobloop-scenery";
    static final String DAY = "images/day.jpg";
    static final String NIGHT = "images/night.jpg";
    /** Size of both pictures. */
    static final double PICTURE_WIDTH = 1536;
    static final double PICTURE_HEIGHT = 1024;
    /** Colours of the pictures (measured): the sky above the horizon, the grass below. */
    static final Color DAY_SKY = Color.web("#33E9FB");
    static final Color DAY_GRASS = Color.web("#75D91E");
    static final Color NIGHT_SKY = Color.web("#3216BB");
    static final Color NIGHT_GRASS = Color.web("#52C026");
    /** The horizon, as a fraction of the height (the grass below). */
    static final double HORIZON = 0.55;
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

    /** The colour behind BlooBloop's centre at height {@code y} of the area (for the choice of his outline). */
    static Color backdropAt(GameContext context, double y) {
        if (!context.settings().backgroundEnabled()) {
            return light(context) ? LIGHT_PLAIN : DARK_PLAIN;
        }
        boolean sky = y < HORIZON * context.heightProperty().get();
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

    /** The opaque boxes of the foreground elements in the game area as it is now. */
    static List<Hideouts.Box> covers(GameContext context) {
        return Foreground.layout(elements(context), context.widthProperty().get(), context.heightProperty().get());
    }

    /**
     * The foreground: the elements standing on the bottom of the area, laid out again when it is resized; to be
     * drawn above BlooBloop, below his gauge. Transparent to the mouse, never gaze targets.
     */
    static Group foreground(GameContext context) {
        Group group = new Group();
        group.setMouseTransparent(true);
        List<Foreground.Element> elements = elements(context);
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        for (Foreground.Element element : elements) {
            // Decoded at its largest size on this screen, never above its own (no blur from an upscaled copy).
            double h = element.heightRatio() * Math.max(height, 1);
            ImageView view = new ImageView(context.assets().image(element.path(), Math.ceil(h * element.aspect()),
                Math.ceil(h)));
            view.setSmooth(true);
            view.setMouseTransparent(true);
            view.getStyleClass().add(FOREGROUND_STYLE);
            group.getChildren().add(view);
        }
        layOut(group, elements, width, height);
        context.scope().listen(context.widthProperty(), (observable, before, now) -> layOut(group, elements,
            now.doubleValue(), context.heightProperty().get()));
        context.scope().listen(context.heightProperty(), (observable, before, now) -> layOut(group, elements,
            context.widthProperty().get(), now.doubleValue()));
        return group;
    }

    private static void layOut(Group group, List<Foreground.Element> elements, double width, double height) {
        List<Hideouts.Box> boxes = Foreground.layout(elements, width, height);
        for (int i = 0; i < boxes.size(); i++) {
            ImageView view = (ImageView) group.getChildren().get(i);
            Hideouts.Box box = boxes.get(i);
            view.setLayoutX(box.x());
            view.setLayoutY(box.y());
            view.setFitWidth(box.width());
            view.setFitHeight(box.height());
        }
    }

    /** Adds the backdrop to the bottom of the game area. */
    static void addTo(GameContext context) {
        Pane root = context.root();
        Rectangle plain = new Rectangle();
        plain.widthProperty().bind(context.widthProperty());
        plain.heightProperty().bind(context.heightProperty());
        plain.setFill(context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? LIGHT_PLAIN : DARK_PLAIN);
        plain.setMouseTransparent(true);
        root.getChildren().addFirst(plain);
        if (!context.settings().backgroundEnabled()) {
            return;
        }
        String path = context.settings().backgroundStyle() == BackgroundStyle.LIGHT ? DAY : NIGHT;
        // Decoded at the size it is shown (never above its own size): no upscaled copy kept in memory.
        double scale = Math.min(1, Cover.scale(PICTURE_WIDTH, PICTURE_HEIGHT, context.widthProperty().get(),
            context.heightProperty().get()));
        Image image = context.assets().image(path, Math.ceil(PICTURE_WIDTH * scale),
            Math.ceil(PICTURE_HEIGHT * scale));
        ImageView picture = new ImageView(image);
        picture.setSmooth(true);
        picture.setMouseTransparent(true);
        picture.getStyleClass().add(PICTURE_STYLE);
        fit(picture, context.widthProperty().get(), context.heightProperty().get());
        context.scope().listen(context.widthProperty(),
            (observable, before, now) -> fit(picture, now.doubleValue(), context.heightProperty().get()));
        context.scope().listen(context.heightProperty(),
            (observable, before, now) -> fit(picture, context.widthProperty().get(), now.doubleValue()));
        root.getChildren().add(1, picture);
    }

    private static void fit(ImageView picture, double width, double height) {
        Image image = picture.getImage();
        Cover.Crop crop = Cover.crop(image.getWidth(), image.getHeight(), width, height);
        picture.setViewport(new Rectangle2D(crop.x(), crop.y(), crop.width(), crop.height()));
        picture.setFitWidth(width);
        picture.setFitHeight(height);
    }
}
