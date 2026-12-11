package net.gazeplay.games.rockpaperscissors;

import javafx.beans.property.DoubleProperty;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import net.gazeplay.games.rockpaperscissors.logic.HandSign;
import net.gazeplay.gaze.GazeEventType;
import net.gazeplay.sdk.DwellRegistration;
import net.gazeplay.sdk.DwellSpec;
import net.gazeplay.sdk.GameContext;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * A sign the player can choose: the v1 {@code ProgressButton(false)} with an invisible circle, the picture (a sixth
 * of the width, at three quarters of the height) and the gauge. Looking at it for 300 ms, then the fixation
 * length (v1 {@code ProgressButton.assignIndicatorUpdatable}) chooses the sign. Registered once: the button is
 * reused at every round, as in v1.
 */
final class HandButton {

    /** Style class of the three buttons (their id is the sign, in lower case). */
    static final String STYLE_CLASS = "rps-hand";
    /** Style class of the gauges. */
    static final String GAUGE_STYLE_CLASS = "rps-gauge";
    /** v1 {@code ProgressButton}: opacity of the gauge while the button is looked at. */
    private static final double GAUGE_OPACITY = 0.5;

    private final HandSign sign;
    private final StackPane node;
    private final Circle circle = new Circle();
    private final ProgressIndicator gauge = new ProgressIndicator(0);

    HandButton(GameContext context, HandSign sign, Consumer<HandSign> chosen) {
        this.sign = sign;
        Image image = context.assets().image(sign.picture());
        ImageView view = new ImageView(image);
        view.setMouseTransparent(true);
        view.fitWidthProperty().bind(context.widthProperty().divide(6));
        view.fitHeightProperty().bind(context.widthProperty().divide(6).multiply(image.getHeight()).divide(image.getWidth()));

        // v1: an invisible circle of radius a third of the smaller side of the picture.
        circle.setFill(Color.LIGHTGREY);
        circle.setVisible(false);
        DoubleProperty smallerSide = image.getWidth() <= image.getHeight() ? view.fitWidthProperty() : view.fitHeightProperty();
        // v1 ProgressButton.init: the gauge is as large as the circle until the first entry.
        context.scope().listen(circle.radiusProperty(), (observable, before, radius) ->
            gauge.setMinSize(2 * radius.doubleValue(), 2 * radius.doubleValue()));
        circle.radiusProperty().bind(smallerSide.divide(3));

        gauge.setMouseTransparent(true);
        gauge.setOpacity(0);
        gauge.setStyle(context.settings().progressBarStyle());
        gauge.getStyleClass().add(GAUGE_STYLE_CLASS);

        node = new StackPane(circle, view, gauge);
        node.getStyleClass().add(STYLE_CLASS);
        node.setId(sign.name().toLowerCase(Locale.ROOT));
        node.layoutXProperty().bind(context.widthProperty().multiply(sign.buttonCentreX()).subtract(view.fitWidthProperty().divide(2)));
        node.layoutYProperty().bind(context.heightProperty().multiply(3.0 / 4.0).subtract(view.fitHeightProperty().divide(2)));

        DwellRegistration dwell = context.gaze().onDwell(node, DwellSpec.button(context.settings().fixationLength()), () -> {
            gauge.setOpacity(0);
            chosen.accept(sign);
        });
        gauge.progressProperty().bind(dwell.progressProperty());
        // v1: the gauge appears at the entry (before the 300 ms delay), resized to the PROGRESS_BAR_SIZE setting,
        // and hides at the exit; a disabled button receives nothing.
        double gaugeScale = context.settings().progressBarSize() / 50.0;
        context.gaze().onGaze(node, (type, x, y) -> {
            if (type == GazeEventType.ENTERED) {
                double size = circle.getRadius() * gaugeScale;
                gauge.setMinSize(size, size);
                gauge.setOpacity(GAUGE_OPACITY);
            } else if (type == GazeEventType.EXITED) {
                gauge.setOpacity(0);
            }
        });
    }

    StackPane node() {
        return node;
    }

    HandSign sign() {
        return sign;
    }

    /** v1 {@code active()}: shown, gauge hidden, reacts to the gaze. */
    void activate() {
        node.setOpacity(1);
        gauge.setOpacity(0);
        node.setDisable(false);
    }

    /** v1 {@code disable()}: hidden and inactive. */
    void remove() {
        node.setOpacity(0);
        node.setDisable(true);
    }

    /**
     * The chosen sign while the result shows (hidden opponent): still shown, but inactive. v1 made it
     * mouse-transparent, which only stopped the mouse; see {@link RockPaperScissorsBoard}.
     */
    void freeze() {
        node.setDisable(true);
    }
}
