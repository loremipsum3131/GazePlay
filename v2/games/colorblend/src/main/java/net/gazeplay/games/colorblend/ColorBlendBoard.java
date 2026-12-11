package net.gazeplay.games.colorblend;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundImage;
import javafx.scene.layout.BackgroundPosition;
import javafx.scene.layout.BackgroundRepeat;
import javafx.scene.layout.BackgroundSize;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.colorblend.logic.ColorMixer;
import net.gazeplay.games.colorblend.logic.PaletteColor;
import net.gazeplay.games.colorblend.logic.Rgb;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

import java.util.Locale;
import java.util.function.DoubleSupplier;

/**
 * The scene of v1 {@code ColorBlend}: the park background, a beige palette of ten colours at the top left with the
 * glass on its right, and the circle in the middle of the game area, which appears at the first colour chosen.
 * Sizes are fractions of the game area (v1: of the screen).
 */
final class ColorBlendBoard {

    /** Style class of the colours of the palette; their ids are {@code colorblend-color-<colour>}. */
    static final String COLOR_STYLE = "colorblend-color";
    static final String GLASS_ID = "colorblend-glass";
    static final String CIRCLE_ID = "colorblend-circle";
    static final String GAUGE_ID = "colorblend-gauge";

    /** v1 sizes, in fractions of the screen width (W) or height (H). */
    private static final double PALETTE_WIDTH = 0.12;
    private static final double PALETTE_HEIGHT = 0.65;
    private static final double COLOR_WIDTH = 0.05;
    private static final double COLOR_HEIGHT = 0.10;
    private static final double GLASS_WIDTH = 0.05;
    private static final double GLASS_HEIGHT = 0.10;
    private static final double CIRCLE_RADIUS = 0.25;
    private static final double GRID_PADDING = 20;
    private static final double GRID_GAP = 25;

    private final GameContext context;
    private final ColorMixer mixer = new ColorMixer();
    /** v1: one gauge shared by all the targets, shown over the looked-at one. */
    private final ProgressIndicator gauge = new ProgressIndicator(0);
    private final Circle circle = new Circle();

    ColorBlendBoard(GameContext context) {
        this.context = context;
    }

    static String colorId(PaletteColor color) {
        return COLOR_STYLE + "-" + color.name().toLowerCase(Locale.ROOT);
    }

    static Color fx(Rgb rgb) {
        return new Color(rgb.red(), rgb.green(), rgb.blue(), 1);
    }

    void start() {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();

        // v1: the park covers the game area (BackgroundSize cover), whatever the background settings.
        Pane area = new Pane();
        area.prefWidthProperty().bind(context.widthProperty());
        area.prefHeightProperty().bind(context.heightProperty());
        area.setBackground(new Background(new BackgroundImage(context.assets().image("images/park.jpg"),
            BackgroundRepeat.NO_REPEAT, BackgroundRepeat.NO_REPEAT, BackgroundPosition.CENTER,
            new BackgroundSize(BackgroundSize.AUTO, BackgroundSize.AUTO, false, false, false, true))));
        context.root().getChildren().add(area);

        double colorWidth = width * COLOR_WIDTH;
        double colorHeight = height * COLOR_HEIGHT;
        // v1: the gauge's minimum size is half a colour; the gauge takes its preferred size (not less).
        gauge.setMinSize(colorWidth / 2, colorHeight / 2);
        gauge.setOpacity(0);
        gauge.setId(GAUGE_ID);
        // v1 made it mouse transparent at the first exit; the gauge must never hide a target from the pointer.
        gauge.setMouseTransparent(true);
        // v1 bound the position of this HBox child to the target (which broke the HBox layout); here it is
        // left out of the layout and placed at the same position when a target is entered.
        gauge.setManaged(false);

        GridPane grid = new GridPane();
        grid.setPadding(new Insets(GRID_PADDING));
        grid.setHgap(GRID_GAP);
        grid.setVgap(GRID_GAP);
        for (PaletteColor color : PaletteColor.values()) {
            Rectangle rectangle = createColor(color, colorWidth, colorHeight);
            grid.add(rectangle, color.column(), color.row());
        }

        Rectangle palette = new Rectangle(width * PALETTE_WIDTH, height * PALETTE_HEIGHT);
        palette.setFill(Color.BEIGE);
        palette.setStroke(Color.BEIGE.darker());
        palette.setStrokeWidth(2);

        // v1: a button showing the glass, stretched to 5 % x 10 % of the screen.
        ImageView glassView = new ImageView(context.assets().image("images/glass.png"));
        glassView.setFitWidth(width * GLASS_WIDTH);
        glassView.setFitHeight(height * GLASS_HEIGHT);
        Button glass = new Button();
        glass.setId(GLASS_ID);
        glass.setGraphic(glassView);
        HBox glassBox = new HBox(glass);
        glassBox.setAlignment(Pos.CENTER);
        register(glass, () -> glassBox.getLayoutX() + glassBox.getWidth() / 2,
            () -> glassBox.getLayoutY() + glassBox.getHeight() / 2, this::reset);

        HBox container = new HBox(new StackPane(palette, grid), glassBox, gauge);
        container.setAlignment(Pos.CENTER);
        area.getChildren().add(container);

        // v1: created at the first colour chosen, above the palette, emptied (not removed) by the glass.
        circle.setId(CIRCLE_ID);
        circle.setRadius(height * CIRCLE_RADIUS);
        circle.setFill(null);
        circle.centerXProperty().bind(context.widthProperty().divide(2));
        circle.centerYProperty().bind(context.heightProperty().divide(2));
        area.getChildren().add(circle);
    }

    private Rectangle createColor(PaletteColor color, double width, double height) {
        Color fill = fx(color.rgb());
        Rectangle rectangle = new Rectangle(width, height);
        rectangle.setFill(fill);
        rectangle.setStroke(fill.darker());
        rectangle.setStrokeWidth(1);
        rectangle.getStyleClass().add(COLOR_STYLE);
        rectangle.setId(colorId(color));
        // v1 positioned the gauge from the colour's position in the palette grid, used in the palette's parent.
        register(rectangle, () -> rectangle.getLayoutX() + rectangle.getWidth() / 2,
            () -> rectangle.getLayoutY() + rectangle.getHeight() / 2, () -> choose(color, rectangle));
        return rectangle;
    }

    /**
     * v1: on entry, a timeline of FIXATION_LENGTH (no start delay) fills the gauge then runs {@code action}; at the
     * exit it stops and the gauge is hidden. Once per visit: the gaze must leave and come back to choose again.
     */
    private void register(Node target, DoubleSupplier centreX, DoubleSupplier centreY, Runnable action) {
        DwellRegistration dwell = context.gaze().onDwell(target,
            DwellSpec.of(context.settings().fixationLength()), action);
        context.gaze().onGaze(target, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                showGauge(dwell, centreX.getAsDouble(), centreY.getAsDouble());
            } else if (type == GazeEventType.EXITED) {
                hideGauge();
            }
        });
    }

    private void showGauge(DwellRegistration dwell, double centreX, double centreY) {
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.progressProperty().bind(dwell.progressProperty());
        gauge.setOpacity(1);
        gauge.autosize();
        gauge.setLayoutX(centreX - gauge.getMinWidth() / 2);
        gauge.setLayoutY(centreY - gauge.getMinHeight() / 2);
    }

    private void hideGauge() {
        gauge.progressProperty().unbind();
        gauge.setOpacity(0);
        gauge.setProgress(0);
    }

    private void choose(PaletteColor color, Rectangle rectangle) {
        if (mixer.choose(color.rgb()) == ColorMixer.Outcome.BLENDED) {
            // v1: the colour blended in keeps a white outline, even after the glass.
            rectangle.setStroke(Color.WHITE);
        }
        circle.setFill(fx(mixer.current().orElseThrow()));
    }

    private void reset() {
        mixer.reset();
        circle.setFill(null);
    }
}
