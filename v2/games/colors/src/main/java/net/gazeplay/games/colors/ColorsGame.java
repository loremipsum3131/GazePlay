package net.gazeplay.games.colors;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import net.gazeplay.games.colors.logic.Drawing;
import net.gazeplay.games.colors.logic.Gallery;
import net.gazeplay.games.colors.logic.GazeAnchor;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.NoVariant;
import net.gazeplay.sdk.ProgressButton;

import java.time.Duration;
import java.util.Optional;

/**
 * Coloring (v1 {@code ColorsGame}): a black-and-white picture on the left, a tool box of colours on the right. A
 * fixation on a zone of the picture fills it with the selected colour (paint bucket, {@link Drawing}); a fixation on
 * a colour selects it. Gauge buttons show the previous and next pictures; the caregiver loads, saves and prints the
 * picture by click. The last picture loaded is kept for the profile and shown at the next game, as in v1.
 */
@GazePlayGame(id = "colors", legacyName = "Coloring", category = {GameCategory.MULTIMEDIA, GameCategory.SELECTION})
public final class ColorsGame implements Game<NoVariant> {

    static final String PICTURE_STYLE = "colors-picture";
    static final String NEXT_STYLE = "colors-next";
    static final String PREVIOUS_STYLE = "colors-previous";

    /** Key of the picture last loaded by the caregiver (ADR-0014). */
    static final String IMAGE_KEY = "v2-last-image";
    /** Key of what the game starts on ({@link Gallery#STATE_CAREGIVER} or {@link Gallery#STATE_DEFAULT}). */
    static final String STATE_KEY = "v2-last-image-state";
    /** v1 setting of the picture last loaded by the caregiver with v1. */
    static final String V1_SETTING = "COLORS_DEFAULT_IMAGE";
    /** Largest side of a picture of the caregiver, in pixels (v1: natural size). */
    static final double MAX_PICTURE_SIZE = 2048;
    /** v1 {@code onGameStarted(3000)}: the game area ignores the pointer for 3 s. */
    static final Duration START_DELAY = Duration.ofSeconds(3);
    /** Name offered when saving the picture. */
    static final String SAVE_NAME = "coloring";

    private static final System.Logger LOG = System.getLogger(ColorsGame.class.getName());

    private final Gallery gallery = new Gallery();
    private final GazeAnchor anchor = new GazeAnchor();
    private GameContext context;
    private Rectangle rectangle;
    private ToolBox toolBox;
    private FollowerGauge pictureGauge;
    private Drawing drawing;
    private WritableImage writable;
    private boolean colorizationEnabled = true;
    /** Whether a picture was shown: a late answer of the storage must not replace it. */
    private boolean pictureShown;
    private Optional<String> savedState = Optional.empty();

    @Override
    public void start(GameContext gameContext, NoVariant variant) {
        this.context = gameContext;
        Pane root = context.root();
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();

        rectangle = new Rectangle(width, height, Color.TRANSPARENT);
        rectangle.getStyleClass().add(PICTURE_STYLE);
        root.getChildren().add(rectangle);

        // v1 order: the picture, the previous / next buttons, the tool box, then the gauges that follow the gaze.
        root.getChildren().add(pageButton("images/next.png", NEXT_STYLE, width - 4.5 * height / 8, () ->
            showBuiltIn(gallery.next())));
        root.getChildren().add(pageButton("images/prev.png", PREVIOUS_STYLE, 0.6 * height / 8, () ->
            showBuiltIn(gallery.previous())));

        Pane followers = new Pane();
        followers.setPickOnBounds(false);
        followers.setMouseTransparent(true);
        toolBox = new ToolBox(context, this, followers, width, height);
        root.getChildren().add(toolBox.node());
        root.getChildren().add(followers);
        pictureGauge = new FollowerGauge(context, followers);
        pictureGauge.gauge().setOnFinish(() -> colorize(anchor.x(), anchor.y()));

        context.gaze().onGaze(rectangle, this::onPictureGaze);
        context.caregiver().onClick(rectangle, () -> colorize(anchor.x(), anchor.y()));

        context.scope().listen(context.widthProperty(), (observable, before, after) -> relayout());
        context.scope().listen(context.heightProperty(), (observable, before, after) -> relayout());

        startPicture();

        // v1 onGameStarted(3000): the game area is disabled (pointer only: the eye tracker still reaches the targets).
        root.setDisable(true);
        context.scope().after(START_DELAY, () -> root.setDisable(false));
    }

    /** v1 previous / next {@code ProgressButton}: picture of {@code height / 8}, 300 ms then the fixation. */
    private Pane pageButton(String image, String style, double x, Runnable action) {
        double height = context.heightProperty().get();
        ImageView view = new ImageView(context.assets().image(image, height / 8, height / 8));
        view.setFitHeight(height / 8);
        view.setFitWidth(height / 8);
        ProgressButton button = new ProgressButton(context, view);
        button.node().setLayoutX(x);
        button.node().setLayoutY(0.2 * view.getFitHeight());
        button.node().getStyleClass().add(style);
        button.arm(action);
        return button.node();
    }

    /** v1 {@code CustomEventHandler}: fixation on a point, restarted when the gaze moves 25 px away. */
    private void onPictureGaze(GazeEventType type, double x, double y) {
        if (!colorizationEnabled) {
            return; // v1: the filters are removed while the colouring is stopped
        }
        switch (type) {
            case ENTERED -> {
                anchor.enter(x, y);
                pictureGauge.moveTo(rectangle, x, y);
                pictureGauge.gauge().start();
            }
            case MOVED -> {
                pictureGauge.moveTo(rectangle, x, y);
                if (anchor.move(x, y)) {
                    pictureGauge.gauge().stop();
                    pictureGauge.gauge().start();
                }
            }
            case EXITED -> pictureGauge.gauge().stop();
        }
    }

    /** Whether a fixation on the picture fills it (v1 {@code drawingEnable}). */
    boolean isColorizationEnabled() {
        return colorizationEnabled;
    }

    /** v1 {@code setEnableColorization}. */
    void setEnableColorization(boolean enabled) {
        if (enabled == colorizationEnabled) {
            return;
        }
        colorizationEnabled = enabled;
        if (!enabled) {
            pictureGauge.gauge().stop();
        }
        toolBox.showColorization(enabled);
    }

    /** v1 {@code colorize}: fills the zone under the point ({@code x}, {@code y}) of the picture. */
    private void colorize(double x, double y) {
        if (drawing == null || !colorizationEnabled) {
            return;
        }
        int pixelX = (int) ((x - rectangle.getX()) * drawing.width() / rectangle.getWidth());
        int pixelY = (int) ((y - rectangle.getY()) * drawing.height() / rectangle.getHeight());
        drawing.resetChanges();
        if (drawing.fill(pixelX, pixelY, toolBox.selectedColor())) {
            refresh();
            context.stats().goalReached();
        }
    }

    /** The game starts on the caregiver's last picture (v2, else v1), or on the default picture. */
    private void startPicture() {
        context.storage().load(STATE_KEY, state -> {
            savedState = state;
            switch (Gallery.startPicture(state)) {
                case SAVED -> context.storage().loadImage(IMAGE_KEY, MAX_PICTURE_SIZE, MAX_PICTURE_SIZE,
                    this::startOn);
                case V1_SETTING -> context.storage().loadV1Image(V1_SETTING, MAX_PICTURE_SIZE, MAX_PICTURE_SIZE,
                    this::startOn);
                case DEFAULT -> startOn(Optional.empty());
            }
        });
    }

    private void startOn(Optional<Image> caregiverPicture) {
        if (pictureShown) {
            return;
        }
        if (caregiverPicture.isPresent()) {
            show(caregiverPicture.get());
        } else {
            show(context.assets().image("images/" + gallery.startOnDefault()));
        }
    }

    /** v1 previous / next: a picture of the game; the caregiver's picture is then forgotten, as in v1. */
    private void showBuiltIn(String picture) {
        show(context.assets().image("images/" + picture));
        if (!savedState.equals(Optional.of(Gallery.STATE_DEFAULT))) {
            savedState = Optional.of(Gallery.STATE_DEFAULT);
            context.storage().save(STATE_KEY, Gallery.STATE_DEFAULT);
        }
    }

    /** v1 "load" button of the caregiver: the picture is shown and kept for the next games. */
    void loadPicture() {
        context.caregiver().chooseImage(context.translations().text("button.load"), MAX_PICTURE_SIZE,
            MAX_PICTURE_SIZE, image -> {
                context.storage().saveImage(IMAGE_KEY, image);
                savedState = Optional.of(Gallery.STATE_CAREGIVER);
                context.storage().save(STATE_KEY, Gallery.STATE_CAREGIVER);
                show(image);
            });
    }

    /** v1 "save" button of the caregiver. */
    void savePicture() {
        if (writable != null) {
            context.caregiver().saveImage(context.translations().text("dialog.save.title"), SAVE_NAME, writable);
        }
    }

    /** v1 "print" button of the caregiver. */
    void printPicture() {
        if (writable != null) {
            context.caregiver().print(writable);
        }
    }

    /** v1 {@code updateImage}: the picture becomes the drawing, in black and white. */
    private void show(Image image) {
        PixelReader reader = image.getPixelReader();
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        if (reader == null || width <= 0 || height <= 0) {
            LOG.log(System.Logger.Level.ERROR, "Colors: unable to read pixels from image");
            return;
        }
        pictureShown = true;
        int[] pixels = new int[width * height];
        reader.getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        drawing = new Drawing(width, height, pixels);
        drawing.toBlackAndWhite();
        writable = new WritableImage(width, height);
        refresh();
        relayout();
    }

    /** Copies the changed pixels of the drawing to the picture shown. */
    private void refresh() {
        if (drawing.hasChanges()) {
            int x = drawing.changedMinX();
            int y = drawing.changedMinY();
            writable.getPixelWriter().setPixels(x, y, drawing.changedMaxX() - x + 1, drawing.changedMaxY() - y + 1,
                PixelFormat.getIntArgbInstance(), drawing.pixels(), y * drawing.width() + x, drawing.width());
            drawing.resetChanges();
        }
        rectangle.setFill(new ImagePattern(writable, 0, 0, 1, 1, true));
    }

    /** v1 {@code updateRectangle} and {@code updateToolBox}. */
    private void relayout() {
        double width = context.widthProperty().get();
        double height = context.heightProperty().get();
        toolBox.layout(width, height);
        if (drawing == null) {
            return;
        }
        double areaWidth = width - ToolBox.toolBoxWidth(width);
        rectangle.setHeight(height);
        double ratio = (double) drawing.height() / drawing.width();
        rectangle.setWidth(height / ratio);
        rectangle.setX((areaWidth - height / ratio) / 2);
    }
}
