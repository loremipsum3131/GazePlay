package net.gazeplay.app;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import net.gazeplay.sdk.BackgroundStyle;

import java.util.List;
import java.util.SplittableRandom;

/**
 * The look of the home screen, in the colours of the letters of the GazePlay logo (the "Rebond" site): the logo and
 * "Rebond" in its letters, confetti on the dark header, the stripe of the four colours, soft bubbles behind the
 * games. Pure decoration: nothing here is ever a gaze target, every node is transparent to the mouse, and nothing
 * moves or blinks.
 */
final class HomeDecor {

    /** Height of the logo in the header, in pixels (the picture is 445 x 88). */
    static final double LOGO_HEIGHT = 48;
    /** Width of the logo in the header, in pixels (its ratio kept). */
    static final double LOGO_WIDTH = LOGO_HEIGHT * 445 / 88;
    /** The four colours of the logo, in the order of its letters. */
    private static final List<String> LETTER_COLOURS = List.of("pink", "blue", "yellow", "green");
    private static final String REBOND = "Rebond";
    /** Same confetti on every run. */
    private static final long CONFETTI_SEED = 20_261_212L;
    private static final int CONFETTI = 46;

    /** Bubbles of the background: centre (fractions of the screen), radius in pixels, colour of the logo. */
    private static final List<Bubble> BUBBLES = List.of(
        new Bubble(-0.02, 0.10, 150, "pink"),
        new Bubble(1.01, 0.22, 190, "blue"),
        new Bubble(0.93, 1.00, 170, "yellow"),
        new Bubble(0.04, 0.95, 130, "green"),
        new Bubble(0.50, 1.06, 110, "pink"),
        new Bubble(0.62, -0.05, 90, "green"));

    private record Bubble(double x, double y, double radius, String colour) {
    }

    private HomeDecor() {
    }

    /** {@code home-light} or {@code home-dark}: the profile's {@code BACKGROUND_STYLE}. */
    static String themeClass(BackgroundStyle style) {
        return style == BackgroundStyle.LIGHT ? "home-light" : "home-dark";
    }

    /** The logo (decoded in the background by the caller, or null when missing) and "Rebond" in its colours. */
    static Node brand(Image logo) {
        HBox brand = new HBox(14);
        brand.setId("menu-brand");
        brand.setAlignment(Pos.CENTER_LEFT);
        if (logo != null) {
            ImageView view = new ImageView(logo);
            view.setId("menu-logo");
            view.setFitHeight(LOGO_HEIGHT);
            view.setPreserveRatio(true);
            view.setSmooth(true);
            view.setAccessibleText("GazePlay");
            view.setMouseTransparent(true);
            // Fixed box: the logo, decoded in the background, never moves "Rebond" or the title when it arrives.
            javafx.scene.layout.StackPane box = new javafx.scene.layout.StackPane(view);
            box.setMinSize(LOGO_WIDTH, LOGO_HEIGHT);
            box.setPrefSize(LOGO_WIDTH, LOGO_HEIGHT);
            box.setMaxSize(LOGO_WIDTH, LOGO_HEIGHT);
            box.setMouseTransparent(true);
            brand.getChildren().add(box);
        }
        HBox letters = new HBox(1);
        letters.setId("menu-rebond");
        letters.setAlignment(Pos.CENTER_LEFT);
        letters.getStyleClass().add("rebond");
        letters.setAccessibleText(REBOND);
        for (int i = 0; i < REBOND.length(); i++) {
            Text letter = new Text(String.valueOf(REBOND.charAt(i)));
            letter.getStyleClass().addAll("rebond-letter", "rebond-" + LETTER_COLOURS.get(i % LETTER_COLOURS.size()));
            // Each letter tilted a little, as the letters of the logo; never animated.
            letter.setRotate(i % 2 == 0 ? -6 : 5);
            letters.getChildren().add(letter);
        }
        letters.setMouseTransparent(true);
        // Three plain effects (dark outline on each letter, white halo, soft shadow): a stroke outside the letters
        // would be far too slow to draw without a graphics card.
        javafx.scene.layout.StackPane shadow = new javafx.scene.layout.StackPane(letters);
        shadow.getStyleClass().add("rebond-shadow");
        shadow.setRotate(-6);
        shadow.setMouseTransparent(true);
        brand.getChildren().add(shadow);
        brand.setMouseTransparent(true);
        return brand;
    }

    /** Fine confetti of the four colours, spread over {@code band} (fixed places, relative to its size). */
    static Node confetti(Region band) {
        Pane layer = decorLayer("menu-confetti");
        SplittableRandom random = new SplittableRandom(CONFETTI_SEED);
        for (int i = 0; i < CONFETTI; i++) {
            Circle dot = new Circle(2 + random.nextDouble() * 2.5);
            dot.getStyleClass().addAll("confetti", "confetti-" + LETTER_COLOURS.get(i % LETTER_COLOURS.size()));
            dot.centerXProperty().bind(band.widthProperty().multiply(random.nextDouble()));
            dot.centerYProperty().bind(band.heightProperty().multiply(0.06 + random.nextDouble() * 0.88));
            layer.getChildren().add(dot);
        }
        return layer;
    }

    /** The stripe of the four colours under the header (as on the site). */
    static Node stripe() {
        HBox stripe = new HBox();
        stripe.setId("menu-stripe");
        stripe.getStyleClass().add("brand-stripe");
        for (String colour : LETTER_COLOURS) {
            Region part = new Region();
            part.getStyleClass().addAll("brand-stripe-part", "stripe-" + colour);
            HBox.setHgrow(part, javafx.scene.layout.Priority.ALWAYS);
            part.setMaxWidth(Double.MAX_VALUE);
            stripe.getChildren().add(part);
        }
        stripe.setMouseTransparent(true);
        return stripe;
    }

    /** Large soft bubbles in the corners, behind the games (they never scroll nor move). */
    static Node bubbles() {
        Pane layer = decorLayer("menu-bubbles");
        for (Bubble each : BUBBLES) {
            Circle bubble = new Circle(each.radius());
            bubble.getStyleClass().addAll("bubble", "bubble-" + each.colour());
            bubble.centerXProperty().bind(layer.widthProperty().multiply(each.x()));
            bubble.centerYProperty().bind(layer.heightProperty().multiply(each.y()));
            layer.getChildren().add(bubble);
        }
        return layer;
    }

    /** A layer that takes the size it is given, never asks for any, clips its shapes and is never picked. */
    private static Pane decorLayer(String id) {
        Pane layer = new Pane();
        layer.setId(id);
        layer.getStyleClass().add("decor");
        layer.setMinSize(0, 0);
        layer.setPrefSize(0, 0);
        layer.setMouseTransparent(true);
        layer.setFocusTraversable(false);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(layer.widthProperty());
        clip.heightProperty().bind(layer.heightProperty());
        layer.setClip(clip);
        return layer;
    }
}
