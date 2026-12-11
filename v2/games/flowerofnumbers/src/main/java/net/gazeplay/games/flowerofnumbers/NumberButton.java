package net.gazeplay.games.flowerofnumbers;

import javafx.beans.binding.DoubleBinding;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazeRegistration;

/**
 * A number object, as the v1 {@code ProgressButton(false)} of {@code createButton}: a hidden circle, the picture
 * and the fixation gauge in a {@code StackPane} (its bounds are the gaze target). Its picture is
 * {@code size} x area width wide; the circle's radius is half the smaller side of the picture.
 */
final class NumberButton {

    /** v1: opacity of the gauge while the button is looked at. */
    private static final double GAUGE_OPACITY = 0.5;

    private final GameContext context;
    private final StackPane node;
    private final Circle circle = new Circle();
    private final ImageView picture;
    private final ProgressIndicator gauge = new ProgressIndicator(0);
    private DwellRegistration dwell;
    private GazeRegistration gaze;

    NumberButton(GameContext context, Image image, double size) {
        this.context = context;
        circle.setFill(Color.LIGHTGREY);
        circle.setVisible(false);
        picture = new ImageView(image);
        picture.setMouseTransparent(true);
        gauge.setMouseTransparent(true);
        gauge.setOpacity(0);
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.getStyleClass().add(FlowerBoard.GAUGE_STYLE_CLASS);
        // v1 ProgressButton.init: the gauge follows the circle's radius until the first entry. A listener on the
        // button's own nodes (collected with them), not in the scope: buttons are created for every token.
        circle.radiusProperty().addListener((observable, before, radius) ->
            gauge.setMinSize(2 * radius.doubleValue(), 2 * radius.doubleValue()));

        DoubleBinding width = context.widthProperty().multiply(size);
        picture.fitWidthProperty().bind(width);
        picture.fitHeightProperty().bind(width.multiply(image.getHeight()).divide(image.getWidth()));
        circle.radiusProperty().bind((image.getWidth() <= image.getHeight()
            ? picture.fitWidthProperty() : picture.fitHeightProperty()).divide(2));
        node = new StackPane(circle, picture, gauge);
    }

    StackPane node() {
        return node;
    }

    ImageView picture() {
        return picture;
    }

    /** v1 {@code button.setDisable(b); button.getButton().setDisable(b)}: a disabled button ignores the gaze. */
    void setDisable(boolean disable) {
        node.setDisable(disable);
        circle.setDisable(disable);
    }

    /** Centre at ({@code x} x area width, {@code y} x area height), following the area size. */
    void bindCentre(double x, double y) {
        node.layoutXProperty().bind(context.widthProperty().multiply(x).subtract(picture.fitWidthProperty().divide(2)));
        node.layoutYProperty().bind(context.heightProperty().multiply(y).subtract(picture.fitHeightProperty().divide(2)));
    }

    /**
     * v1 {@code assignIndicatorUpdatable}: once looked at for 300 ms then the fixation length, {@code action} runs.
     * The gauge shows from the entry, at the user's colour and size, and hides at the exit or when it fires.
     */
    void arm(Runnable action) {
        disarm();
        dwell = context.gaze().onDwell(node, DwellSpec.button(context.settings().fixationLength()), () -> {
            gauge.setOpacity(0);
            action.run();
        });
        gauge.progressProperty().bind(dwell.progressProperty());
        gaze = context.gaze().onGaze(node, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                // v1 sizeProgressIndicator: radius x PROGRESS_BAR_SIZE / 50.
                double side = circle.getRadius() * context.settings().progressBarSize() / 50;
                gauge.setMinSize(side, side);
                gauge.setOpacity(GAUGE_OPACITY);
            } else if (type == GazeEventType.EXITED) {
                gauge.setOpacity(0);
            }
        });
    }

    /** Stops reacting to the gaze (v1 {@code removeEventFilter}). */
    void disarm() {
        if (dwell != null) {
            gauge.progressProperty().unbind();
            gauge.setProgress(0);
            gauge.setOpacity(0);
            dwell.close();
            gaze.close();
            dwell = null;
            gaze = null;
        }
    }
}
