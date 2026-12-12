package net.gazeplay.games.catchbloobloop;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.catchbloobloop.logic.Cover;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.GameContext;

/**
 * The backdrop of the game: a cartoon meadow by day (light background style) or a garden at night (dark style),
 * covering the whole area without being stretched; a plain colour when the backgrounds are turned off. Behind
 * everything, transparent to the mouse, never a gaze target.
 */
final class Scenery {

    /** Style class of the picture (tests). */
    static final String PICTURE_STYLE = "catchbloobloop-scenery";
    static final String DAY = "images/day.jpg";
    static final String NIGHT = "images/night.jpg";
    /** Size of both pictures. */
    static final double PICTURE_WIDTH = 1536;
    static final double PICTURE_HEIGHT = 1024;
    /** Dominant colour of each picture (the sky, measured on the middle of the picture): BlooBloop's backdrop. */
    static final Color DAY_SKY = Color.web("#96D6FC");
    static final Color NIGHT_SKY = Color.web("#24418D");
    /** Plain colours when the backgrounds are turned off. */
    static final Color DARK_PLAIN = Color.web("#1E2B45");
    static final Color LIGHT_PLAIN = Color.web("#EAF2FA");

    private Scenery() {
    }

    /** The colour behind BlooBloop for these settings (for the choice of his outline). */
    static Color backdrop(GameContext context) {
        boolean light = context.settings().backgroundStyle() == BackgroundStyle.LIGHT;
        if (context.settings().backgroundEnabled()) {
            return light ? DAY_SKY : NIGHT_SKY;
        }
        return light ? LIGHT_PLAIN : DARK_PLAIN;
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
