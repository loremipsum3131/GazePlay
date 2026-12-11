package net.gazeplay.games.flowerofnumbers;

import javafx.beans.binding.DoubleBinding;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.ProgressButton;

/**
 * A number object, as the v1 {@code ProgressButton(false)} of {@code createButton}: a hidden circle, the picture
 * and the fixation gauge in a {@code StackPane} (its bounds are the gaze target). Its picture is
 * {@code size} x area width wide; the circle's radius is half the smaller side of the picture.
 */
final class NumberButton {

    private final GameContext context;
    private final ProgressButton button;
    private final Circle circle;
    private final ImageView picture;

    NumberButton(GameContext context, Image image, double size) {
        this.context = context;
        picture = new ImageView(image);
        button = new ProgressButton(context, picture);
        circle = button.disc();
        circle.setVisible(false);
        button.gauge().getStyleClass().add(FlowerBoard.GAUGE_STYLE_CLASS);

        DoubleBinding width = context.widthProperty().multiply(size);
        picture.fitWidthProperty().bind(width);
        picture.fitHeightProperty().bind(width.multiply(image.getHeight()).divide(image.getWidth()));
        circle.radiusProperty().bind((image.getWidth() <= image.getHeight()
            ? picture.fitWidthProperty() : picture.fitHeightProperty()).divide(2));
    }

    StackPane node() {
        return button.node();
    }

    ImageView picture() {
        return picture;
    }

    /** v1 {@code button.setDisable(b); button.getButton().setDisable(b)}: a disabled button ignores the gaze. */
    void setDisable(boolean disable) {
        button.node().setDisable(disable);
        circle.setDisable(disable);
    }

    /** Centre at ({@code x} x area width, {@code y} x area height), following the area size. */
    void bindCentre(double x, double y) {
        button.node().layoutXProperty().bind(context.widthProperty().multiply(x).subtract(picture.fitWidthProperty().divide(2)));
        button.node().layoutYProperty().bind(context.heightProperty().multiply(y).subtract(picture.fitHeightProperty().divide(2)));
    }

    /**
     * v1 {@code assignIndicatorUpdatable}: once looked at for 300 ms then the fixation length, {@code action} runs.
     * The gauge shows from the entry, at the user's colour and size, and hides at the exit or when it fires.
     */
    void arm(Runnable action) {
        button.arm(action);
    }

    /** Stops reacting to the gaze (v1 {@code removeEventFilter}). */
    void disarm() {
        button.disarm();
    }
}
